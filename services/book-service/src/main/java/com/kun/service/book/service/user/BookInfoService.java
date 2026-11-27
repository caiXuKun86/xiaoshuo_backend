package com.kun.service.book.service.user;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.common.database.page.PageResult;
import com.kun.service.book.domain.BookInfo;
import com.kun.service.book.dto.user.req.BookInfoPageReqDTO;
import com.kun.service.book.dto.user.req.BookSearchPageReqDTO;
import com.kun.service.book.dto.user.resp.BookInfoDetailRespDTO;
import com.kun.service.book.dto.user.resp.BookInfoPageRespDTO;
import com.kun.service.book.mq.event.BookRatingUpdateEvent;

import java.util.List;
import java.util.Map;

/**
* @author Lenovo
* @description 针对表【book_info(图书信息主表)】的数据库操作Service
* @createDate 2026-09-25 10:39:19
*/
public interface BookInfoService extends IService<BookInfo> {

    PageResult<BookInfoPageRespDTO> queryBookInfoPage(BookInfoPageReqDTO bookPageReqDTO);

    BookInfoDetailRespDTO queryBookInfoDetail(Long id);




    PageResult<BookInfoPageRespDTO> searchBookPage(BookSearchPageReqDTO bookSearchPageReqDTO);



    void batchUpdateBookRating(List<BookRatingUpdateEvent> batchList);

    void batchUpdateBookCollectCount(Map<Long, Integer> countMap);

    void updateBookClickBatch(Map<Long, Integer> countMap);
}
