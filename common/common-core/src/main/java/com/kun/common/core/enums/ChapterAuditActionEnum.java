package com.kun.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ChapterAuditActionEnum {
    PASS(1, "审核通过"),
    REJECT(2, "审核驳回"),
    OFFLINE(3, "强制下架");
    private final Integer code;
    private final String desc;
    public static ChapterAuditActionEnum getByCode(Integer code) {
        for (ChapterAuditActionEnum e : values()) {
            if (e.code.equals(code)) return e;
        }
        return null;
    }
}