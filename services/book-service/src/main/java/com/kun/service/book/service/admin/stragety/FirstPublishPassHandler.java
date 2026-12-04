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

import java.time.LocalDateTime;

/**
 * 策略3：首次审核通过
 * 动作：PASS (1)
 * 原审核状态：PUBLISH_AUDIT (1)
 * 原展示状态：UNPUBLISHED (0)
 * 流程：draft 目录移动到 publish 目录，上线展示并计入字数
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FirstPublishPassHandler implements ChapterAuditHandler {

    private final BookChapterService bookChapterService;
    private final BookInfoMapper bookInfoMapper;
    private final OssTemplate ossTemplate;
    private final CacheUtil cacheUtil;

    @Override
    public boolean supports(Integer actionCode, BookChapter bookChapter) {
        if (bookChapter == null) return false;
        return ChapterAuditActionEnum.PASS.getCode().equals(actionCode)
                && ChapterAuditStatusEnum.PUBLISH_AUDIT.getCode().equals(bookChapter.getAuditStatus())
                && ChapterDisplayStatusEnum.UNPUBLISHED.getCode().equals(bookChapter.getDisplayStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(BookChapter bookChapter,String remark) {
        Long bookId = bookChapter.getBookId();

        // 1. 校验前置章节是否存在待审核任务，确保章节顺序发布
        boolean existsPreAwaiting = bookChapterService.lambdaQuery()
                .eq(BookChapter::getBookId, bookId)
                .eq(BookChapter::getAuditStatus, ChapterAuditStatusEnum.PUBLISH_AUDIT.getCode())
                .lt(BookChapter::getChapterIndex, bookChapter.getChapterIndex())
                .exists();
        if (existsPreAwaiting) {
            throw new BusinessException(ResultCode.CHAPTER_PRE_AWAIT_AUDITING);
        }

        // 2. OSS 文件流转：从 draft 目录移动至 publish 目录
        String baseOssPath = bookChapter.getOssPath();
        String draftPath = ChapterPathUtils.toDraftPath(baseOssPath);
        String publishPath = ChapterPathUtils.toPublishPath(baseOssPath);
        ossTemplate.moveFile(draftPath, publishPath);

        // 3. 更新章节表状态：对外发布可见，审核任务置为无
        LocalDateTime now = LocalDateTime.now();
        boolean update = bookChapterService.lambdaUpdate()
                .set(BookChapter::getDisplayStatus, ChapterDisplayStatusEnum.PUBLISHED.getCode())
                .set(BookChapter::getAuditStatus, ChapterAuditStatusEnum.NONE.getCode())
                .set(BookChapter::getPublishTime, now)
                .set(BookChapter::getAuditMessage, StrUtil.isNotBlank(remark) ? remark : "")
                .eq(BookChapter::getId, bookChapter.getId())
                .eq(BookChapter::getAuditStatus, ChapterAuditStatusEnum.PUBLISH_AUDIT.getCode())
                .update();
        if (!update) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }

        // 4. 更新书籍主表：累加书籍字数，并判断是否需要更新最新章节信息
        BookInfo bookInfo = bookInfoMapper.selectById(bookId);
        boolean isNewestChapter = bookInfo.getLatestChapterId() == null || bookInfo.getLatestChapterId() <= bookChapter.getId();
        int updateInfo = bookInfoMapper.update(
                new LambdaUpdateWrapper<BookInfo>()
                        .eq(BookInfo::getId, bookId)
                        .setSql("word_count=word_count+" + bookChapter.getWordCount())
                        .set(isNewestChapter, BookInfo::getLatestChapterId, bookChapter.getId())
                        .set(isNewestChapter, BookInfo::getLatestChapterName, bookChapter.getChapterName())
                        .set(isNewestChapter, BookInfo::getLatestChapterTime, now)
        );
        if (updateInfo < 1) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }

        // 5. 清理缓存
        cacheUtil.delete(String.format(RedisKeyConstants.CACHE_BOOK_CATALOG, bookId, "ASC"));
        cacheUtil.delete(String.format(RedisKeyConstants.CACHE_BOOK_CATALOG, bookId, "DESC"));
        cacheUtil.delete(String.format(RedisKeyConstants.BOOK_INFO_PREFIX, bookId));

        log.info("章节首次审核通过成功, bookId: {}, chapterId: {}", bookId, bookChapter.getId());
    }
}
