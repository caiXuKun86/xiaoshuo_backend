package com.kun.service.book.service.admin.stragety;

import com.kun.common.core.enums.ChapterAuditActionEnum;
import com.kun.common.core.enums.ChapterAuditStatusEnum;
import com.kun.common.core.enums.ChapterDisplayStatusEnum;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.oss.template.OssTemplate;
import com.kun.common.oss.util.ChapterPathUtils;
import com.kun.service.book.domain.BookChapter;
import com.kun.service.book.service.BookChapterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 策略7：修改审核驳回
 * 动作：REJECT (2)
 * 原审核状态：UPDATE_AUDIT (2)
 * 原展示状态：PUBLISHED (1)
 * 流程：线上 publish 内容不变（读者继续读旧版），清理 update 暂存文件，设置 auditStatus 为 REJECTED
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UpdatePublishRejectHandler implements ChapterAuditHandler {

    private final BookChapterService bookChapterService;
    private final OssTemplate ossTemplate;

    @Override
    public boolean supports(Integer actionCode, BookChapter bookChapter) {
        if (bookChapter == null) return false;
        return ChapterAuditActionEnum.REJECT.getCode().equals(actionCode)
                && ChapterAuditStatusEnum.UPDATE_AUDIT.getCode().equals(bookChapter.getAuditStatus())
                && ChapterDisplayStatusEnum.PUBLISHED.getCode().equals(bookChapter.getDisplayStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(BookChapter bookChapter) {
        // 1. 清理 update 目录下的待审暂存文件
        String updatePath = ChapterPathUtils.toUpdatePath(bookChapter.getOssPath());
        try {
            ossTemplate.deleteFile(updatePath);
        } catch (Exception e) {
            log.warn("修改审核驳回清理 update 目录文件失败: {}", updatePath, e);
        }

        // 2. 更新数据库：displayStatus 保持 PUBLISHED 不变（读者继续正常阅读），auditStatus 置为 REJECTED
        boolean update = bookChapterService.lambdaUpdate()
                .set(BookChapter::getDisplayStatus, ChapterDisplayStatusEnum.PUBLISHED.getCode())
                .set(BookChapter::getAuditStatus, ChapterAuditStatusEnum.REJECTED.getCode())
                .eq(BookChapter::getId, bookChapter.getId())
                .eq(BookChapter::getAuditStatus, ChapterAuditStatusEnum.UPDATE_AUDIT.getCode())
                .update();
        if (!update) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }

        log.info("章节修改审核驳回成功, bookId: {}, chapterId: {}", bookChapter.getBookId(), bookChapter.getId());
    }
}
