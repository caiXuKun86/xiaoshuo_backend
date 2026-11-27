package com.kun.service.book.controller.user;

import com.kun.common.core.result.Result;
import com.kun.service.book.dto.user.req.ChapterExchangeReqDTO;
import com.kun.service.book.dto.user.resp.ChapterDetailRespDTO;
import com.kun.service.book.dto.user.resp.ChapterExchangeRespDTO;
import com.kun.service.book.service.user.BookChapterService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/book/chapter")
@RequiredArgsConstructor
public class BookChapterController {

    private final BookChapterService bookChapterService;


    @GetMapping("/{bookId}/{chapterId}/content")
    public Result<ChapterDetailRespDTO> queryChapterDetail(@PathVariable("bookId") Long bookId, @PathVariable("chapterId") Long chapterId) {
        ChapterDetailRespDTO bookChapterQueryRespDTO = bookChapterService.queryChapterDetail(bookId, chapterId);
        return Result.success(bookChapterQueryRespDTO);
    }

    @PostMapping("/exchange")
    public Result<ChapterExchangeRespDTO> exchangeChapter(@RequestBody ChapterExchangeReqDTO chapterExchangeReqDTO) {
        ChapterExchangeRespDTO chapterExchangeRespDTO = bookChapterService.exchangeChapter(chapterExchangeReqDTO);
        return Result.success(chapterExchangeRespDTO);

    }




}
