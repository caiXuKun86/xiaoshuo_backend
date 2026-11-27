package com.kun.service.book.controller.user;

import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.book.dto.user.req.BookInfoPageReqDTO;
import com.kun.service.book.dto.user.resp.BookInfoDetailRespDTO;
import com.kun.service.book.dto.user.resp.BookInfoPageRespDTO;
import com.kun.service.book.dto.user.resp.ChapterListRespDTO;
import com.kun.service.book.service.user.BookChapterService;
import com.kun.service.book.service.user.BookInfoService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/book")
@RequiredArgsConstructor
public class BookInfoController {

    private final BookInfoService bookInfoService;
    private final BookChapterService bookChapterService;

    @GetMapping("/filter")
    public Result<PageResult<BookInfoPageRespDTO>> queryBookInfoPage(BookInfoPageReqDTO bookInfoPageReqDTO) {
        PageResult<BookInfoPageRespDTO> pageResult = bookInfoService.queryBookInfoPage(bookInfoPageReqDTO);
        return Result.success(pageResult);
    }

    @GetMapping("/detail/{id}")
    public Result<BookInfoDetailRespDTO> queryBookInfoDetail(@PathVariable("id") Long id) {
        BookInfoDetailRespDTO bookDetailQueryRespDTO = bookInfoService.queryBookInfoDetail(id);
        return Result.success(bookDetailQueryRespDTO);
    }

    @GetMapping("/{bookId}/catalog")
    public Result<List<ChapterListRespDTO>> queryBookCatalog(
            @PathVariable("bookId") Long bookId,
            @RequestParam(name = "sortOrder", required = false, defaultValue = "ASC") String sortOrder) {
        List<ChapterListRespDTO> bookCatalogQueryRespDTO = bookChapterService.queryBookChapterList(bookId, sortOrder);
        return Result.success(bookCatalogQueryRespDTO);
    }
}
