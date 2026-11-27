package com.kun.service.book.service.admin.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.common.core.enums.*;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.database.page.PageResult;
import com.kun.common.oss.template.OssTemplate;
import com.kun.common.oss.util.ChapterPathUtils;
import com.kun.service.book.domain.BookChapter;
import com.kun.service.book.domain.BookInfo;
import com.kun.service.book.dto.admin.req.ChapterBatchSetChargeReqDTO;
import com.kun.service.book.dto.admin.req.ChapterPageReqDTO;
import com.kun.service.book.dto.admin.req.ChapterStatusPatchRepDTO;
import com.kun.service.book.dto.admin.resp.ChapterBatchSetChargeRespDTO;
import com.kun.service.book.dto.admin.resp.ChapterDetailRespDTO;
import com.kun.service.book.dto.admin.resp.ChapterPageRespDTO;
import com.kun.service.book.mapper.BookChapterMapper;
import com.kun.service.book.mapper.BookInfoMapper;
import com.kun.service.book.service.admin.BookChapterService;
import com.kun.service.book.service.admin.stragety.ChapterAuditHandler;
import com.kun.service.book.service.admin.stragety.ChapterAuditHandlerFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * @author Lenovo
 * @description 针对表【book_chapter(章节目录表)】的数据库操作Service实现
 * @createDate 2026-09-25 10:39:19
 */

@Slf4j
@RequiredArgsConstructor
@Service("adminBookChapterServiceImpl")
public class BookChapterServiceImpl extends ServiceImpl<BookChapterMapper, BookChapter> implements BookChapterService {

    private final BookInfoMapper bookInfoMapper;
    private final OssTemplate ossTemplate;
    private final ChapterAuditHandlerFactory chapterAuditHandlerFactory;

    @Override
    public PageResult<ChapterPageRespDTO> queryChapterPage(ChapterPageReqDTO reqDTO) {
        Integer auditStatus = reqDTO.getAuditStatus();
        Integer displayStatus = reqDTO.getDisplayStatus();
        Integer isCharge = reqDTO.getIsCharge();
        Long bookId = reqDTO.getBookId();
        String chapterName = reqDTO.getChapterName();
        if (bookId != null) {
            Long count = bookInfoMapper.selectCount(new LambdaQueryWrapper<BookInfo>().eq(BookInfo::getId, bookId));
            if (count < 1) {
                throw new BusinessException(ResultCode.BOOK_NOT_FOUND);
            }
        }


        LambdaQueryWrapper<BookChapter> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(auditStatus != null, BookChapter::getAuditStatus, auditStatus)
                .eq(displayStatus != null, BookChapter::getDisplayStatus, displayStatus)
                .eq(isCharge != null, BookChapter::getIsCharge, isCharge)
                .eq(bookId != null, BookChapter::getBookId, bookId)
                .likeRight(StrUtil.isNotBlank(chapterName), BookChapter::getChapterName, chapterName);

        // 5. 排序规则：若未传自定义排序，默认按发布时间倒序
        if (!StringUtils.hasText(reqDTO.getSortField())) {
            queryWrapper.orderByDesc(BookChapter::getPublishTime);
        }

        // 6. 执行分页查询
        Page<BookChapter> page = this.page(reqDTO.toPage(), queryWrapper);

        return PageResult.of(page, bookChapter -> BeanUtil.copyProperties(bookChapter, ChapterPageRespDTO.class));
    }

    @Override
    public ChapterDetailRespDTO queryChapterDetail(Long chapterId, String type) {

        BookChapter bookChapter = this.getById(chapterId);
        if (bookChapter == null) {
            throw new BusinessException(ResultCode.CHAPTER_NOT_FOUND);
        }

        String basePath = bookChapter.getOssPath();
        Integer displayStatus = bookChapter.getDisplayStatus();
        Integer auditStatus = bookChapter.getAuditStatus();
        String ossPath;
        if (ChapterDisplayStatusEnum.UNPUBLISHED.getCode().equals(displayStatus)) {
            ossPath = ChapterPathUtils.toDraftPath(basePath);
        } else if (ChapterAuditStatusEnum.NONE.getCode().equals(auditStatus)) {
            ossPath = ChapterPathUtils.toPublishPath(basePath);
        } else {
            if (type.equals("publish")) {
                ossPath = ChapterPathUtils.toPublishPath(basePath);
            } else {
                ossPath = ChapterPathUtils.toUpdatePath(basePath);

            }

        }
        String content = null;

        content = ossTemplate.readChapterContent(ossPath);


        ChapterDetailRespDTO chapterDetailRespDTO = new ChapterDetailRespDTO();
        BeanUtil.copyProperties(bookChapter, chapterDetailRespDTO);
        chapterDetailRespDTO.setContent(content);
        return chapterDetailRespDTO;

    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void patchChapterStatus(Long chapterId, ChapterStatusPatchRepDTO chapterStatusPatchRepDTO) {
        Integer status = chapterStatusPatchRepDTO.getStatus();
        String auditMessage = chapterStatusPatchRepDTO.getAuditMessage();

        ChapterAuditActionEnum actionEnum = ChapterAuditActionEnum.getByCode(status);
        if (actionEnum == null) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "审核操作参数无效");
        }

        BookChapter bookChapter = this.getById(chapterId);
        if (bookChapter == null) {
            throw new BusinessException(ResultCode.CHAPTER_NOT_FOUND);
        }

        // 获取对应的策略处理器
        ChapterAuditHandler handler = chapterAuditHandlerFactory.getHandler(actionEnum.getCode(), bookChapter);
        if (handler == null) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "不支持的状态流转");
        }

        // 执行状态变更与 OSS 文件流转
        handler.handle(bookChapter,auditMessage);
    }


    @Override
    public ChapterBatchSetChargeRespDTO setChapterChargeBatch(ChapterBatchSetChargeReqDTO chapterBatchSetChargeReqDTO) {

        Long bookId = chapterBatchSetChargeReqDTO.getBookId();
        Integer startChapterIndex = chapterBatchSetChargeReqDTO.getStartChapterIndex();
        Integer endChapterIndex = chapterBatchSetChargeReqDTO.getEndChapterIndex();
        Integer requiredPoints = chapterBatchSetChargeReqDTO.getRequiredPoints();

        BookInfo bookInfo = bookInfoMapper.selectById(bookId);
        if (bookInfo == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND,"图书不存在");
        }
        if (ObjUtil.hasNull(bookInfo, startChapterIndex)) {
            throw new BusinessException(ResultCode.PARAM_INVALID);
        }

        int count = baseMapper.update(new LambdaUpdateWrapper<BookChapter>()
                .set(BookChapter::getIsCharge, ChapterChargeEnum.CHARGE.getCode())
                .set(BookChapter::getRequiredPoints, requiredPoints)
                .eq(BookChapter::getBookId, bookId)
                .ge(BookChapter::getChapterIndex, startChapterIndex)
                .le(endChapterIndex != null, BookChapter::getChapterIndex, endChapterIndex));

        if (count < 1) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }
        return new ChapterBatchSetChargeRespDTO(count);

    }

    @Override
    public void deleteChapter(Long chapterId) {
        BookChapter bookChapter = this.getById(chapterId);
        if (bookChapter == null) {
            throw new BusinessException(ResultCode.CHAPTER_NOT_FOUND);
        }
        Integer displayStatus = bookChapter.getDisplayStatus();
        Integer auditStatus = bookChapter.getAuditStatus();
        if (!ChapterDisplayStatusEnum.UNPUBLISHED.getCode().equals(displayStatus) || !ChapterAuditStatusEnum.NONE.getCode().equals(auditStatus)) {
            throw new BusinessException(ResultCode.CHAPTER_CANNOT_EDIT, "只能删除草稿章节"); // 待审核中，禁止覆盖为草稿
        }
        boolean delete = this.removeById(chapterId);
        if (!delete) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "删除失败");
        }
    }


}




