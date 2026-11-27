package com.kun.service.book.service.admin;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.common.database.page.PageResult;
import com.kun.service.book.domain.BookChapter;
import com.kun.service.book.dto.admin.req.ChapterBatchSetChargeReqDTO;
import com.kun.service.book.dto.admin.req.ChapterPageReqDTO;
import com.kun.service.book.dto.admin.req.ChapterStatusPatchRepDTO;
import com.kun.service.book.dto.admin.resp.ChapterBatchSetChargeRespDTO;
import com.kun.service.book.dto.admin.resp.ChapterDetailRespDTO;
import com.kun.service.book.dto.admin.resp.ChapterPageRespDTO;

/**
 * @author Lenovo
 * @description 针对表【book_chapter(章节目录表)】的数据库操作Service
 * @createDate 2026-09-25 10:39:19
 */
public interface BookChapterService extends IService<BookChapter> {


    PageResult<ChapterPageRespDTO> queryChapterPage(ChapterPageReqDTO chapterPageReqDTO);

    ChapterDetailRespDTO queryChapterDetail(Long chapterId, String type);

    void patchChapterStatus(Long chapterId, ChapterStatusPatchRepDTO chapterStatusPatchRepDTO);

    ChapterBatchSetChargeRespDTO setChapterChargeBatch(ChapterBatchSetChargeReqDTO chapterBatchSetChargeReqDTO);

    void deleteChapter(Long chapterId);
}
