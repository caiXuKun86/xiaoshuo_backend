package com.kun.service.book.service.admin.stragety;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.kun.common.core.enums.ChapterAuditActionEnum;
import com.kun.common.core.enums.ChapterAuditStatusEnum;
import com.kun.common.core.enums.ChapterDisplayStatusEnum;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.oss.template.OssTemplate;
import com.kun.common.oss.util.ChapterPathUtils;
import com.kun.common.redis.constant.RedisKeyConstants;
import com.kun.common.redis.util.CacheUtil;
import com.kun.service.book.domain.BookChapter;
import com.kun.service.book.domain.BookInfo;
import com.kun.service.book.mapper.BookInfoMapper;
import com.kun.service.book.service.user.BookChapterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 策略：强制下架
 * 动作：OFFLINE (3)
 * 允许条件：必须是已发布章节 (displayStatus == PUBLISHED)，且当前无修改待审任务 (auditStatus 为 NONE 或 REJECTED)
 * 流程：
 * 1. 若此前存在驳回的 update 暂存文件，尝试清理
 * 2. 将 publish 目录下的内容移动至 draft 目录（供作者后续重新修改或编辑）
 * 3. displayStatus 置为 UNPUBLISHED（读者不可见），auditStatus 复位为 NONE
 * 4. 扣减书籍总字数
 * 5. 若下架的是当前最新章节，自动无缝回退更新为剩余的最新已发布章节
 * 6. 清理书籍与目录缓存
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChapterOfflineHandler implements ChapterAuditHandler {

    private final BookChapterService bookChapterService;
    private final BookInfoMapper bookInfoMapper;
    private final OssTemplate ossTemplate;
    private final CacheUtil cacheUtil;

    @Override
    public boolean supports(Integer actionCode, BookChapter bookChapter) {
        if (bookChapter == null) {
            return false;
        }
        // 1. 操作动作必须为强制下架
        boolean isOfflineAction = ChapterAuditActionEnum.OFFLINE.getCode().equals(actionCode);
        if (!isOfflineAction) {
            return false;
        }

        // 2. 必须是已发布的章节
        boolean isPublished = ChapterDisplayStatusEnum.PUBLISHED.getCode().equals(bookChapter.getDisplayStatus());

        // 3. 审核状态必须是 NONE 或 REJECTED
        Integer auditStatus = bookChapter.getAuditStatus();
        boolean isAllowedAuditStatus = ChapterAuditStatusEnum.NONE.getCode().equals(auditStatus)
                || ChapterAuditStatusEnum.REJECTED.getCode().equals(auditStatus);

        return isPublished && isAllowedAuditStatus;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(BookChapter bookChapter, String remark) {
        Long bookId = bookChapter.getBookId();
        String baseOssPath = bookChapter.getOssPath();

        // 1. 若此前存在驳回的 update 暂存文件，尝试清理
        if (ChapterAuditStatusEnum.REJECTED.getCode().equals(bookChapter.getAuditStatus())) {
            String updatePath = ChapterPathUtils.toUpdatePath(baseOssPath);
            ossTemplate.deleteFile(updatePath);

        }

        // 2. OSS 文件流转：将 publish 目录下的正式内容移动至 draft 目录，供作者后续重新修改或编辑
        String publishPath = ChapterPathUtils.toPublishPath(baseOssPath);
        String draftPath = ChapterPathUtils.toDraftPath(baseOssPath);
        if (ossTemplate.doesObjectExist(publishPath)) {
            ossTemplate.moveFile(publishPath, draftPath);
        } else {
            log.warn("强制下架章节未找到 publish 目录文件, publishPath: {}", publishPath);
        }

        // 3. 更新章节状态：displayStatus 置为 UNPUBLISHED，auditStatus 复位为 NONE
        boolean update = bookChapterService.lambdaUpdate()
                .set(BookChapter::getDisplayStatus, ChapterDisplayStatusEnum.UNPUBLISHED.getCode())
                .set(BookChapter::getAuditStatus, ChapterAuditStatusEnum.NONE.getCode())
                .set(StrUtil.isNotBlank(remark), BookChapter::getAuditMessage, remark)
                .eq(BookChapter::getId, bookChapter.getId())
                .eq(BookChapter::getDisplayStatus, ChapterDisplayStatusEnum.PUBLISHED.getCode())
                .update();
        if (!update) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }

        // 4. 判断下架的章节是否为当前书籍的最新章节
        BookInfo bookInfo = bookInfoMapper.selectById(bookId);
        boolean isNewestChapter = bookInfo.getLatestChapterId() == null || bookInfo.getLatestChapterId() <= bookChapter.getId();

        BookChapter remainingLatestChapter = null;
        if (isNewestChapter) {
            // 重新查询该书剩余的、最新已发布的章节 (排除当前被下架的章节)
            remainingLatestChapter = bookChapterService.lambdaQuery()
                    .eq(BookChapter::getBookId, bookId)
                    .eq(BookChapter::getDisplayStatus, ChapterDisplayStatusEnum.PUBLISHED.getCode())
                    .ne(BookChapter::getId, bookChapter.getId())
                    .orderByDesc(BookChapter::getChapterIndex)
                    .last("LIMIT 1")
                    .one();
        }

        // 5. 扣减书籍总字数，并按需回退更新最新章节
        int wordCountToDeduct = bookChapter.getWordCount() != null ? bookChapter.getWordCount() : 0;
        int updateBook = bookInfoMapper.update(
                new LambdaUpdateWrapper<BookInfo>()
                        .eq(BookInfo::getId, bookId)
                        .setSql("word_count = GREATEST(0, word_count - " + wordCountToDeduct + ")")
                        .set(isNewestChapter, BookInfo::getLatestChapterId, remainingLatestChapter != null ? remainingLatestChapter.getId() : null)
                        .set(isNewestChapter, BookInfo::getLatestChapterName, remainingLatestChapter != null ? remainingLatestChapter.getChapterName() : "")
                        .set(isNewestChapter, BookInfo::getLatestChapterTime, remainingLatestChapter != null ? remainingLatestChapter.getPublishTime() : null)
        );
        if (updateBook < 1) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }

        // 6. 清理缓存
        cacheUtil.delete(String.format(RedisKeyConstants.CACHE_BOOK_CATALOG, bookId, "ASC"));
        cacheUtil.delete(String.format(RedisKeyConstants.CACHE_BOOK_CATALOG, bookId, "DESC"));
        cacheUtil.delete(String.format(RedisKeyConstants.BOOK_INFO_PREFIX, bookId));

        log.info("章节强制下架成功, bookId: {}, chapterId: {}", bookId, bookChapter.getId());
    }
}
