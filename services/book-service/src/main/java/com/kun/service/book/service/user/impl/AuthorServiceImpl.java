package com.kun.service.book.service.user.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.api.client.UserFeignClient;
import com.kun.api.dto.user.RegisterWriterDTO;
import com.kun.api.dto.user.UserDTO;
import com.kun.common.core.context.UserContextHolder;
import com.kun.common.core.enums.AuthorStatusTypeEnum;
import com.kun.common.core.enums.BookOpStatusEnum;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.service.book.domain.Author;
import com.kun.service.book.domain.BookInfo;
import com.kun.service.book.dto.user.req.AuthorRegisterReqDTO;
import com.kun.service.book.dto.user.resp.AuthorDetailQueryRespDTO;
import com.kun.service.book.dto.user.resp.AuthorRegisterRespDTO;
import com.kun.service.book.mapper.AuthorMapper;
import com.kun.service.book.mapper.BookInfoMapper;
import com.kun.service.book.service.user.AuthorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * @author Lenovo
 * @description 针对表【author(作家/笔名表)】的数据库操作Service实现
 * @createDate 2026-09-25 10:39:19
 */
@RequiredArgsConstructor
@Service
@Slf4j
public class AuthorServiceImpl extends ServiceImpl<AuthorMapper, Author> implements AuthorService {

    private final BookInfoMapper bookInfoMapper;
    private final UserFeignClient userFeignClient;

    @Override
    public AuthorDetailQueryRespDTO queryBookDetailById(Long id) {

        Author author = this.getById(id);
        if (author == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND,"用户不存在");
        }

        List<BookInfo> bookInfoList = bookInfoMapper.selectList(
                new LambdaQueryWrapper<BookInfo>()
                        .eq(BookInfo::getAuthorId, author.getId())
                        .eq(BookInfo::getStatus, BookOpStatusEnum.ON_SHELF.getCode())
        );
        AuthorDetailQueryRespDTO authorDetailQueryRespDTO = new AuthorDetailQueryRespDTO();
        BeanUtil.copyProperties(author, authorDetailQueryRespDTO);
        authorDetailQueryRespDTO.setAuthorId(author.getId());

        authorDetailQueryRespDTO.setTotalBookCount(bookInfoList.size());
        authorDetailQueryRespDTO.setTotalWordCount(bookInfoList.stream()
                .mapToInt(book -> book.getWordCount() != null ? book.getWordCount() : 0)
                .sum());
        authorDetailQueryRespDTO.setBooks(bookInfoList.stream().map(bookInfo -> {
            AuthorDetailQueryRespDTO.BookInfoDTO bookInfoDTO = new AuthorDetailQueryRespDTO.BookInfoDTO();
            BeanUtil.copyProperties(bookInfo, bookInfoDTO);
            bookInfoDTO.setBookId(bookInfo.getId());
            return bookInfoDTO;
        }).collect(Collectors.toList()));
        return authorDetailQueryRespDTO;

    }

    @Override
    @Transactional(rollbackFor = Exception.class) // 💡 1. 务必加上本地事务注解
    public AuthorRegisterRespDTO registerAuthor(AuthorRegisterReqDTO authorRegisterReqDTO) {
        Long userId = UserContextHolder.getUserId();
        String penName = authorRegisterReqDTO.getPenName();
        String intro = authorRegisterReqDTO.getIntro();

        // 2. 本地前置校验
        Long count = this.lambdaQuery().eq(Author::getUserId, userId).count();
        if (count > 0) {
            throw new BusinessException(ResultCode.WRITER_ALREADY_REGISTER);
        }
        count = this.lambdaQuery().eq(Author::getPenName, penName).count();
        if (count > 0) {
            throw new BusinessException(ResultCode.PAN_NAME_ALREADY_EXISTED);
        }

        // 3. 【只读】远程获取用户资料（读操作幂等且安全，不影响数据状态）
        UserDTO userDTO = userFeignClient.getUserById(userId).checkAndGetData();

        // 4. 【本地写】先保存本地 author 档案
        Author author = new Author();
        author.setUserId(userId);
        author.setPenName(penName);
        author.setStatus(AuthorStatusTypeEnum.NORMAL.getCode());
        author.setAvatar(userDTO.getAvatar());
        author.setIntro(intro);

        boolean save = this.save(author);
        if (!save) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "保存作家失败");
        }

        // 5. 【远程写（放在最后一步）】激活用户的作家标识
        // 💡 关键：若此处远程调用超时或失败抛出异常，外层的 @Transactional 会自动将第 4 步插入的 author 回滚撤销！
        userFeignClient.registerWriter(RegisterWriterDTO.builder().userId(userId).isWriter(1).build()).checkAndGetData();

        AuthorRegisterRespDTO authorRegisterRespDTO = new AuthorRegisterRespDTO();
        BeanUtil.copyProperties(author, authorRegisterRespDTO);
        return authorRegisterRespDTO;
    }
}




