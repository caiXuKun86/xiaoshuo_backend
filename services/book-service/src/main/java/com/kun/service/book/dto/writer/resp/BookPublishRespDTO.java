package com.kun.service.book.dto.writer.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BookPublishRespDTO implements Serializable {


    @Serial
    private static final long serialVersionUID = 1L;
    /**
     * 图书主键 ID (雪花算法)
     */
    private Long bookId;

    /**
     * 小说书名
     */
    private String bookName;

    /**
     * 作者 ID
     */
    private Long authorId;

    /**
     * 作者笔名 (冗余展示)
     */
    private String authorName;

    /**
     * 分类 ID
     */
    private Integer categoryId;

    /**
     * 分类名称 (冗余展示)
     */
    private String categoryName;
    /**
     * 分类 ID
     */
    private Integer channelId;

    /**
     * 封面图 OSS 地址
     */
    private String coverUrl;

    /**
     * 作品简介
     */
    private String description;

    /**
     * 标签 (逗号隔开，如"穿越,系统")
     */
    private List<String> tags;


}

