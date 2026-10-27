package com.kun.common.core.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 章节发布状态枚举 (book_chapter.status)
 */
@Getter
@AllArgsConstructor
public enum ChapterDisplayStatusEnum {
    //（新建草稿、首次待审核、首次驳回等，读者不可见）
    UNPUBLISHED(0, "未发布"),
    //（读者可见）
    PUBLISHED(1, "已发布");

    private final Integer code;
    private final String description;

    public static ChapterDisplayStatusEnum getByCode(Integer code){
        if(code==null){
            return null;
        }
        for (ChapterDisplayStatusEnum value : ChapterDisplayStatusEnum.values()) {
            if(value.getCode().equals(code)){
                return value;
            }
        }
        return null;
    }

}
