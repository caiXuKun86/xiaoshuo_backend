package com.kun.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 章节发布状态枚举 (book_chapter.status)
 */
@Getter
@AllArgsConstructor
public enum ChapterAuditStatusEnum {
    NONE (0, "无审核任务"),
    PUBLISH_AUDIT(1, "首次发布待审核"),
    UPDATE_AUDIT(2, "修改待审核"),
    REJECTED(3, "审核驳回");

    private final Integer code;
    private final String description;

    public static ChapterAuditStatusEnum getByCode(Integer code){
        if(code==null){
            return null;
        }
        for (ChapterAuditStatusEnum value : ChapterAuditStatusEnum.values()) {
            if(value.getCode().equals(code)){
                return value;
            }
        }
        return null;
    }

}
