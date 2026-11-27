package com.kun.service.book.controller.admin;

import com.kun.common.core.aop.RequireRole;
import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.book.dto.admin.req.BookInfoPageReqDTO;
import com.kun.service.book.dto.admin.resp.BookInfoDashboardRespDTO;
import com.kun.service.book.dto.admin.resp.BookInfoDetailRespDTO;
import com.kun.service.book.dto.admin.resp.BookInfoPageRespDTO;
import com.kun.service.book.service.admin.BookInfoService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RequireRole
@RestController("adminBookInfoController")
@RequestMapping("/book/admin")
@RequiredArgsConstructor
public class BookInfoController {

    private final BookInfoService bookInfoService;

    @GetMapping("/list")
    public Result<PageResult<BookInfoPageRespDTO>> queryBookInfoPage(BookInfoPageReqDTO bookInfoPageReqDTO) {
        PageResult<BookInfoPageRespDTO> pageResult = bookInfoService.queryBookInfoPage(bookInfoPageReqDTO);
        return Result.success(pageResult);
    }

    @GetMapping("/{bookId}")
    public Result<BookInfoDetailRespDTO> queryBookInfoDetail(@PathVariable("bookId") Long bookId) {
        BookInfoDetailRespDTO bookInfoDetailRespDTO = bookInfoService.queryBookInfoDetail(bookId);
        return Result.success(bookInfoDetailRespDTO);
    }

    @PatchMapping("/{bookId}/status")
    public Result<Void> patchBookInfoStatus(@PathVariable("bookId") Long bookId, @RequestParam("status") Integer status) {
        bookInfoService.patchBookInfoStatus(bookId, status);
        return Result.success();

    }

    @DeleteMapping("/{bookId}")
    public Result<Void> deleteBookInfo(@PathVariable("bookId") Long bookId) {
        bookInfoService.deleteBookInfo(bookId);
        return Result.success();
    }

    @GetMapping("/dashboard")
    public Result<BookInfoDashboardRespDTO> queryBookInfoDashboard() {
        BookInfoDashboardRespDTO bookInfoDashboardRespDTO = bookInfoService.queryBookInfoDashboard();
        return Result.success(bookInfoDashboardRespDTO);

    }


}
