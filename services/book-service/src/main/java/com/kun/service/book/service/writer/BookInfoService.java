package com.kun.service.book.service.writer;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.service.book.domain.BookInfo;
import com.kun.service.book.dto.writer.req.BookInfoUpdateReqDTO;
import com.kun.service.book.dto.writer.req.BookPublishReqDTO;
import com.kun.service.book.dto.writer.resp.BookInfoDetailRespDTO;
import com.kun.service.book.dto.writer.resp.BookInfoListRespDTO;
import com.kun.service.book.dto.writer.resp.BookPublishRespDTO;
import com.kun.service.book.dto.writer.resp.BookStatsRespDTO;

import java.util.List;

/**
 * @author Lenovo
 * @description 针对表【book_info(图书信息主表)】的数据库操作Service
 * @createDate 2026-09-25 10:39:19
 */
public interface BookInfoService extends IService<BookInfo> {



    BookInfoDetailRespDTO queryBookInfoDetail(Long bookId);

    BookPublishRespDTO publishBook(BookPublishReqDTO bookPublishReqDTO);

    void updateBookInfo(Long bookId, BookInfoUpdateReqDTO bookInfoUpdateReqDTO);

    void overBook(Long bookId);

    BookStatsRespDTO queryBookStats();

    List<BookInfoListRespDTO> queryMyBookInfoPage();
}
