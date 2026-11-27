package com.kun.service.shelf.controller.user;

import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.shelf.dto.user.req.BookShelfAddReqDTO;
import com.kun.service.shelf.dto.user.req.BookShelfMergeReqDTO;
import com.kun.service.shelf.dto.user.req.BookShelfPageReqDTO;
import com.kun.service.shelf.dto.user.req.BookShelfSyncReqDTO;
import com.kun.service.shelf.dto.user.resp.BookShelfAddRespDTO;
import com.kun.service.shelf.dto.user.resp.BookShelfPageRespDTO;
import com.kun.service.shelf.dto.user.resp.BookShelfSyncRespDTO;
import com.kun.service.shelf.dto.user.resp.ReadingProgressQueryRespDTO;
import com.kun.service.shelf.service.user.BookshelfService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/shelf")
@RequiredArgsConstructor
public class ShelfController {

    private final BookshelfService bookshelfService;

    @GetMapping("/list")
    public Result<PageResult<BookShelfPageRespDTO>> pageBookShelfList(BookShelfPageReqDTO bookShelfPageReqDTO) {
        PageResult<BookShelfPageRespDTO> pageResult = bookshelfService.pageBookShelfList(bookShelfPageReqDTO);
        return Result.success(pageResult);
    }

    @PostMapping("/add")
    public Result<BookShelfAddRespDTO> addBook2Shelf(@RequestBody BookShelfAddReqDTO bookShelfAddReqDTO) {
        BookShelfAddRespDTO bookShelfAddRespDTO = bookshelfService.addBook2Shelf(bookShelfAddReqDTO);
        return Result.success(bookShelfAddRespDTO);
    }

    @DeleteMapping("/{bookId}")
    public Result<Void> removeBooksShelf(@PathVariable("bookId") Long bookId) {
        bookshelfService.removeBook2Shelf(bookId);
        return Result.success();
    }

    @PostMapping("/progress/sync")
    public Result<BookShelfSyncRespDTO> syncProgress(@RequestBody BookShelfSyncReqDTO bookShelfSyncReqDTO) {
        BookShelfSyncRespDTO bookShelfSyncRespDTO = bookshelfService.syncProgress(bookShelfSyncReqDTO);
        return Result.success(bookShelfSyncRespDTO);
    }

    @GetMapping("/progress/{bookId}")
    public Result<ReadingProgressQueryRespDTO> getProgress(@PathVariable("bookId") Long bookId) {
        ReadingProgressQueryRespDTO readingProgressQueryRespDTO = bookshelfService.getProgressByBookId(bookId);
        return Result.success(readingProgressQueryRespDTO);
    }
    @PostMapping("/merge")
    public Result<Void> mergeShelf(@RequestBody BookShelfMergeReqDTO bookShelfMergeReqDTO){
        bookshelfService.mergeShelf(bookShelfMergeReqDTO);
        return Result.success();
    }


}
