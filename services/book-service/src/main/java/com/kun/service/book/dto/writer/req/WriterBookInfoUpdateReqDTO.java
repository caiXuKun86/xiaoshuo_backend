package com.kun.service.book.dto.writer.req;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class WriterBookInfoUpdateReqDTO implements Serializable {

    /**
     * 小说书名
     */
    private String bookName;

    /**
     * 频道 ID (父级分类)
     */
    private Integer channelId;

    /**
     * 分类 ID (子级分类)
     */
    private Integer categoryId;

    /**
     * 封面图 OSS 地址
     */
    private String coverUrl;

    /**
     * 作品简介
     */
    private String description;

    /**
     * 标签列表
     */
    private List<String> tags;

}
