package com.kun.service.book.service.admin.stragety;

import cn.hutool.core.util.StrUtil;
import com.kun.common.core.enums.ChapterAuditActionEnum;
import com.kun.common.core.enums.ChapterAuditStatusEnum;
import com.kun.common.core.enums.ChapterDisplayStatusEnum;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.service.book.domain.BookChapter;
import com.kun.service.book.service.user.BookChapterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 策略4：首次审核驳回
 * 动作：REJECT (2)
 * 原审核状态：PUBLISH_AUDIT (1)
 * 原展示状态：UNPUBLISHED (0)
 * 流程：草稿文件保留在 draft 目录，状态标记为 REJECTED，读者不可见
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FirstPublishRejectHandler implements ChapterAuditHandler {

    private final BookChapterService bookChapterService;

    @Override
    public boolean supports(Integer actionCode, BookChapter bookChapter) {
        if (bookChapter == null) return false;
        return ChapterAuditActionEnum.REJECT.getCode().equals(actionCode)
                && ChapterAuditStatusEnum.PUBLISH_AUDIT.getCode().equals(bookChapter.getAuditStatus())
                && ChapterDisplayStatusEnum.UNPUBLISHED.getCode().equals(bookChapter.getDisplayStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(BookChapter bookChapter,String remark) {
        // 1. OSS 文件保持留在 draft 目录中，供作者下次修改后重新提审

        // 2. 更新数据库：displayStatus 保持 UNPUBLISHED，auditStatus 置为 REJECTED
        boolean update = bookChapterService.lambdaUpdate()
                .set(BookChapter::getDisplayStatus, ChapterDisplayStatusEnum.UNPUBLISHED.getCode())
                .set(BookChapter::getAuditStatus, ChapterAuditStatusEnum.REJECTED.getCode())
                .set(StrUtil.isNotBlank(remark),BookChapter::getAuditMessage,remark)
                .eq(BookChapter::getId, bookChapter.getId())
                .eq(BookChapter::getAuditStatus, ChapterAuditStatusEnum.PUBLISH_AUDIT.getCode())
                .update();
        if (!update) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }

        log.info("章节首次审核驳回成功, bookId: {}, chapterId: {}", bookChapter.getBookId(), bookChapter.getId());
    }
}
