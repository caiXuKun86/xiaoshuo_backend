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
 * 策略6：修改审核通过
 * 动作：PASS (1)
 * 原审核状态：UPDATE_AUDIT (2)
 * 原展示状态：PUBLISHED (1)
 * 流程：update 目录文件移动覆盖至 publish 目录，读者无缝切换新版，重算字数差额，复位 auditStatus
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UpdatePublishPassHandler implements ChapterAuditHandler {

    private final BookChapterService bookChapterService;
    private final BookInfoMapper bookInfoMapper;
    private final OssTemplate ossTemplate;
    private final CacheUtil cacheUtil;

    @Override
    public boolean supports(Integer actionCode, BookChapter bookChapter) {
        if (bookChapter == null) return false;
        return ChapterAuditActionEnum.PASS.getCode().equals(actionCode)
                && ChapterAuditStatusEnum.UPDATE_AUDIT.getCode().equals(bookChapter.getAuditStatus())
                && ChapterDisplayStatusEnum.PUBLISHED.getCode().equals(bookChapter.getDisplayStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(BookChapter bookChapter,String remark) {
        Long bookId = bookChapter.getBookId();
        String baseOssPath = bookChapter.getOssPath();
        String updatePath = ChapterPathUtils.toUpdatePath(baseOssPath);
        String publishPath = ChapterPathUtils.toPublishPath(baseOssPath);

        // 1. 读取修改后的正文，重新计算字数与段落数
        String newContent = ossTemplate.readChapterContent(updatePath);


        int newWordCount = computeContentLength(newContent);
        int newParagraphCount = countParagraphs(newContent);
        int oldWordCount = bookChapter.getWordCount() != null ? bookChapter.getWordCount() : 0;
        int deltaWordCount = newWordCount - oldWordCount;

        // 2. OSS 文件流转：将 update 覆盖至 publish，并清理 update 中的暂存文件
        ossTemplate.moveFile(updatePath, publishPath);

        // 3. 更新章节表：displayStatus 保持 PUBLISHED，auditStatus 复位为 NONE，同步最新字数与段落
        boolean update = bookChapterService.lambdaUpdate()
                .set(BookChapter::getDisplayStatus, ChapterDisplayStatusEnum.PUBLISHED.getCode())
                .set(BookChapter::getAuditStatus, ChapterAuditStatusEnum.NONE.getCode())
                .set(BookChapter::getWordCount, newWordCount)
                .set(BookChapter::getParagraphCount, newParagraphCount)
                .set(BookChapter::getAuditMessage, StrUtil.isNotBlank(remark) ? remark : "")
                .eq(BookChapter::getId, bookChapter.getId())
                .eq(BookChapter::getAuditStatus, ChapterAuditStatusEnum.UPDATE_AUDIT.getCode())
                .update();
        if (!update) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }

        // 4. 若字数发生变动，同步更新书籍总字数
        if (deltaWordCount != 0) {
            int updateInfo = bookInfoMapper.update(
                    new LambdaUpdateWrapper<BookInfo>()
                            .eq(BookInfo::getId, bookId)
                            .setSql("word_count=word_count+" + deltaWordCount)
            );
            if (updateInfo < 1) {
                throw new BusinessException(ResultCode.OPERATION_FAILED);
            }
        }

        // 5. 清理缓存
        cacheUtil.delete(String.format(RedisKeyConstants.CACHE_BOOK_CATALOG, bookId, "ASC"));
        cacheUtil.delete(String.format(RedisKeyConstants.CACHE_BOOK_CATALOG, bookId, "DESC"));
        cacheUtil.delete(String.format(RedisKeyConstants.BOOK_INFO_PREFIX, bookId));

        log.info("章节修改审核通过成功, bookId: {}, chapterId: {}, deltaWordCount: {}", bookId, bookChapter.getId(), deltaWordCount);
    }

    private int computeContentLength(String content) {
        if (StrUtil.isBlank(content)) {
            return 0;
        }
        int count = 0;
        for (char c : content.toCharArray()) {
            if (c >= '\u4e00' && c <= '\u9fa5') {
                count++;
            }
        }
        return count;
    }

    private int countParagraphs(String content) {
        if (StrUtil.isBlank(content)) {
            return 0;
        }
        String[] lines = content.split("\n");
        int count = 0;
        for (String line : lines) {
            if (StrUtil.isNotBlank(line)) {
                count++;
            }
        }
        return count;
    }
}
