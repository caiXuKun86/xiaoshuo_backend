package com.kun.service.book.service.writer;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.service.book.domain.BookChapter;
import com.kun.service.book.dto.writer.req.ChapterDraftAddReqDTO;
import com.kun.service.book.dto.writer.req.ChapterUpdateReqDTO;
import com.kun.service.book.dto.writer.resp.*;

import java.util.List;

/**
 * @author Lenovo
 * @description 针对表【book_chapter(章节目录表)】的数据库操作Service
 * @createDate 2026-09-25 10:39:19
 */
public interface BookChapterService extends IService<BookChapter> {


    List<ChapterListRespDTO> queryBookChapterList(Long bookId, String sortOrder);

    ChapterDetailRespDTO queryBookChapter(Long chapterId, String type);

    ChapterDraftAddRespDTO addChapterDraft(ChapterDraftAddReqDTO chapterDraftAddReqDTO);

    ChapterPublishRespDTO publishChapter(ChapterDraftAddReqDTO chapterPublishReqDTO);

    ChapterUpdateRespDTO updateChapter(ChapterUpdateReqDTO chapterUpdateReqDTO, Long chapterId);

    void deleteChapter(Long chapterId);
}
