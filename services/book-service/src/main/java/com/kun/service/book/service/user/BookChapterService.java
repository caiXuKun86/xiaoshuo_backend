package com.kun.service.book.service.user;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.service.book.domain.BookChapter;
import com.kun.service.book.domain.BookInfo;
import com.kun.service.book.dto.user.req.ChapterExchangeReqDTO;
import com.kun.service.book.dto.user.resp.ChapterDetailRespDTO;
import com.kun.service.book.dto.user.resp.ChapterExchangeRespDTO;
import com.kun.service.book.dto.user.resp.ChapterListRespDTO;

import java.util.List;

/**
* @author Lenovo
* @description 针对表【book_chapter(章节目录表)】的数据库操作Service
* @createDate 2026-09-25 10:39:19
*/
public interface BookChapterService extends IService<BookChapter> {

    ChapterDetailRespDTO queryChapterDetail(Long bookId, Long chapterId);

    ChapterExchangeRespDTO exchangeChapter(ChapterExchangeReqDTO chapterExchangeReqDTO);

    void doExchangeChapter(long userId, BookChapter bookChapter, BookInfo bookInfo) ;

    List<ChapterListRespDTO> queryBookChapterList(Long bookId, String sortOrder);
}
