package com.kun.service.book.controller.admin;

import com.kun.common.core.aop.RequireRole;
import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.book.dto.admin.req.ChapterBatchSetChargeReqDTO;
import com.kun.service.book.dto.admin.req.ChapterPageReqDTO;
import com.kun.service.book.dto.admin.req.ChapterStatusPatchRepDTO;
import com.kun.service.book.dto.admin.resp.ChapterBatchSetChargeRespDTO;
import com.kun.service.book.dto.admin.resp.ChapterDetailRespDTO;
import com.kun.service.book.dto.admin.resp.ChapterPageRespDTO;
import com.kun.service.book.service.admin.BookChapterService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RequireRole
@RestController("adminBookChapterController")
@RequestMapping("/book/admin/chapter")
@RequiredArgsConstructor
public class BookChapterController {

    private final BookChapterService bookChapterService;


    @GetMapping("/list")
    public Result<PageResult<ChapterPageRespDTO>> queryChapterPage(ChapterPageReqDTO chapterPageReqDTO) {
        PageResult<ChapterPageRespDTO> pageResult = bookChapterService.queryChapterPage(chapterPageReqDTO);
        return Result.success(pageResult);
    }

    @GetMapping("/{chapterId}")
    public Result<ChapterDetailRespDTO> queryChapterDetail(@PathVariable Long chapterId, @RequestParam(required = false, defaultValue = "update") String type) {
        ChapterDetailRespDTO chapterDetailRespDTO = bookChapterService.queryChapterDetail(chapterId,type);
        return Result.success(chapterDetailRespDTO);
    }

    @PatchMapping("/{chapterId}/status")
    public Result<Void> patchChapterStatus(@PathVariable Long chapterId, @RequestBody ChapterStatusPatchRepDTO chapterStatusPatchRepDTO) {
        bookChapterService.patchChapterStatus(chapterId, chapterStatusPatchRepDTO);
        return Result.success();
    }

    @PostMapping("/batch-charge")
    public Result<ChapterBatchSetChargeRespDTO> setChapterChargeBatch(@RequestBody ChapterBatchSetChargeReqDTO chapterBatchSetChargeReqDTO) {
        ChapterBatchSetChargeRespDTO chapterBatchSetChargeRespDTO = bookChapterService.setChapterChargeBatch(chapterBatchSetChargeReqDTO);
        return Result.success(chapterBatchSetChargeRespDTO);
    }

    @DeleteMapping("/{chapterId}")
    public Result<Void> deleteChapter(@PathVariable Long chapterId) {
        bookChapterService.deleteChapter(chapterId);
        return Result.success();

    }


}