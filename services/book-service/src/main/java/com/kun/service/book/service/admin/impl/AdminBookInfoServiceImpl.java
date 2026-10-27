package com.kun.service.book.service.admin.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.common.core.enums.BookOpStatusEnum;
import com.kun.common.core.enums.ChapterAuditStatusEnum;
import com.kun.common.core.enums.ChapterStatusEnum;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.database.page.PageResult;
import com.kun.service.book.domain.BookChapter;
import com.kun.service.book.domain.BookInfo;
import com.kun.service.book.domain.Category;
import com.kun.service.book.dto.admin.req.AdminBookInfoPageReqDTO;
import com.kun.service.book.dto.admin.resp.AdminBookInfoDashboardRespDTO;
import com.kun.service.book.dto.admin.resp.AdminBookInfoDetailRespDTO;
import com.kun.service.book.dto.admin.resp.AdminBookInfoPageRespDTO;
import com.kun.service.book.mapper.BookChapterMapper;
import com.kun.service.book.mapper.BookInfoMapper;
import com.kun.service.book.mapper.CategoryMapper;
import com.kun.service.book.service.admin.AdminBookInfoService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;

/**
 * @author Lenovo
 * @description 针对表【book_info(图书信息主表)】的数据库操作Service实现
 * @createDate 2026-09-25 10:39:19
 */

@RequiredArgsConstructor
@Service
public class AdminBookInfoServiceImpl extends ServiceImpl<BookInfoMapper, BookInfo> implements AdminBookInfoService {

    private final CategoryMapper categoryMapper;
    private final BookChapterMapper bookChapterMapper;

    @Override
    public PageResult<AdminBookInfoPageRespDTO> queryBookInfoPage(AdminBookInfoPageReqDTO reqDTO) {

        String bookName = reqDTO.getBookName();
        String authorName = reqDTO.getAuthorName();
        Long categoryId = reqDTO.getCategoryId();
        Integer status = reqDTO.getStatus();
        Integer bookStatus = reqDTO.getBookStatus();

        LambdaQueryWrapper<BookInfo> queryWrapper = new LambdaQueryWrapper<>();

        queryWrapper
                .like(StringUtils.hasText(bookName), BookInfo::getBookName, bookName)
                .like(StringUtils.hasText(authorName), BookInfo::getAuthorName, authorName)
                .eq(categoryId != null, BookInfo::getCategoryId, categoryId)
                .eq(status != null, BookInfo::getStatus, status)
                .eq(bookStatus != null, BookInfo::getBookStatus, bookStatus);

        // 5. 排序规则：若未传自定义排序，默认按更新时间倒序
        if (!StringUtils.hasText(reqDTO.getSortField())) {
            queryWrapper.orderByDesc(BookInfo::getLatestChapterTime);
        }

        // 6. 执行分页查询
        Page<BookInfo> page = this.page(reqDTO.toPage(), queryWrapper);

        return PageResult.of(page, bookInfo -> {
            AdminBookInfoPageRespDTO dto = new AdminBookInfoPageRespDTO();
            BeanUtils.copyProperties(bookInfo, dto);
            dto.setTags(parseTags(bookInfo.getTags()));
            return dto;
        });
    }

    @Override
    public AdminBookInfoDetailRespDTO queryBookInfoDetail(Long bookId) {
        BookInfo bookInfo = this.getById(bookId);
        if (bookInfo == null) {
            throw new BusinessException(ResultCode.BOOK_NOT_FOUND);
        }
        AdminBookInfoDetailRespDTO bookInfoDetailRespDTO = new AdminBookInfoDetailRespDTO();
        BeanUtil.copyProperties(bookInfo, bookInfoDetailRespDTO);
        bookInfoDetailRespDTO.setTags(parseTags(bookInfo.getTags()));
        return bookInfoDetailRespDTO;
    }

    @Override
    public void patchBookInfoStatus(Long bookId, Integer status) {
        BookInfo bookInfo = this.getById(bookId);
        if (bookInfo == null) {
            throw new BusinessException(ResultCode.BOOK_NOT_FOUND);
        }
        if (status == null || BookOpStatusEnum.getByCode(status) == null) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "状态不存在");
        }
        boolean update = this.lambdaUpdate()
                .eq(BookInfo::getId, bookId)
                .set(BookInfo::getStatus, status)
                .update();
        if (!update) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }
    }

    @Override
    public void deleteBookInfo(Long bookId) {
        BookInfo bookInfo = this.getById(bookId);
        if (bookInfo == null) {
            throw new BusinessException(ResultCode.BOOK_NOT_FOUND);
        }
        if (bookInfo.getLatestChapterId() != null) {
            throw new BusinessException(ResultCode.BOOK_CANNOT_DELETE);
        }
        boolean delete = this.removeById(bookId);
        if (!delete) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }
    }

    @Override
    public AdminBookInfoDashboardRespDTO queryBookInfoDashboard() {
        AdminBookInfoDashboardRespDTO dto = baseMapper.countBookStats(0, 1, 1, 0);

        int totalCategories = categoryMapper.selectCount(new LambdaQueryWrapper<Category>()).intValue();
        int auditingChapters = bookChapterMapper.selectCount(new LambdaQueryWrapper<BookChapter>()
                .in(BookChapter::getAuditStatus, ChapterAuditStatusEnum.PUBLISH_AUDIT.getCode(), ChapterAuditStatusEnum.UPDATE_AUDIT.getCode())
        ).intValue();
        dto.setTotalCategories(totalCategories);
        dto.setAuditingChapters(auditingChapters);
        return dto;
    }

    /**
     * 解析标签字符串 (支持逗号分隔与 JSON 数组格式)
     */
    private List<String> parseTags(String tagsStr) {
        if (!StringUtils.hasText(tagsStr)) {
            return Collections.emptyList();
        }
        String t = tagsStr.trim();
        if (t.startsWith("[") && t.endsWith("]")) {
            try {
                return JSONUtil.toList(t, String.class);
            } catch (Exception ignored) {
            }
        }
        return List.of(t.split(","));
    }
}
