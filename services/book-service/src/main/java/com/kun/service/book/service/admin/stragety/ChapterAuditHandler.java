package com.kun.service.book.service.admin.stragety;

import com.kun.service.book.domain.BookChapter;

public interface ChapterAuditHandler {
    /**
     * 核心业务处理
     */
    void handle(BookChapter bookChapter,String remark);

    /**
     * 策略支持的匹配维度：
     * 是否支持当前 (审核动作 + 章节当前完整状态) 组合
     */
    boolean supports(Integer actionCode, BookChapter bookChapter);
}
