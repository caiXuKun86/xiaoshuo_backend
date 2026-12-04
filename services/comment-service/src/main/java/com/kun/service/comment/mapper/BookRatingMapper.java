package com.kun.service.comment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kun.service.comment.domain.BookRating;
import com.kun.service.comment.dto.user.resp.BookRatingDetailRespDTO;
import org.apache.ibatis.annotations.Param;

/**
* @author Lenovo
* @description 针对表【book_rating(书籍评分表)】的数据库操作Mapper
* @createDate 2026-10-02 19:42:59
* @Entity com.kun.service.comment.domain.BookRating
*/
public interface BookRatingMapper extends BaseMapper<BookRating> {

    /**
     * 聚合查询书籍评分分布、均分及当前用户评分信息
     */
    BookRatingDetailRespDTO selectBookRatingDetail(@Param("bookId") Long bookId,
                                                   @Param("userId") Long userId);
}




