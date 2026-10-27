package com.kun.service.book.service.admin.stragety;

import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.service.book.domain.BookChapter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 章节审核与流转策略工厂
 */
@Component
@RequiredArgsConstructor
public class ChapterAuditHandlerFactory {

    private final List<ChapterAuditHandler> handlers;

    /**
     * 根据 审核操作动作 + 章节实体上下文 路由匹配对应的处理器
     *
     * @param actionCode  审核操作 (1: PASS, 2: REJECT, 3: OFFLINE)
     * @param bookChapter 章节实体当前完整信息
     * @return 对应的策略处理器
     */
    public ChapterAuditHandler getHandler(Integer actionCode, BookChapter bookChapter) {
        return handlers.stream()
                .filter(h -> h.supports(actionCode, bookChapter))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ResultCode.PARAM_INVALID, "当前章节状态无法执行该操作"));
    }
}
