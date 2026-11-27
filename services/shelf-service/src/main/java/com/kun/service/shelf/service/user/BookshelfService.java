package com.kun.service.shelf.service.user;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.api.dto.shelf.ShelfDTO;
import com.kun.common.database.page.PageResult;
import com.kun.service.shelf.domain.Bookshelf;
import com.kun.service.shelf.dto.user.req.BookShelfAddReqDTO;
import com.kun.service.shelf.dto.user.req.BookShelfMergeReqDTO;
import com.kun.service.shelf.dto.user.req.BookShelfPageReqDTO;
import com.kun.service.shelf.dto.user.req.BookShelfSyncReqDTO;
import com.kun.service.shelf.dto.user.resp.BookShelfAddRespDTO;
import com.kun.service.shelf.dto.user.resp.BookShelfPageRespDTO;
import com.kun.service.shelf.dto.user.resp.BookShelfSyncRespDTO;
import com.kun.service.shelf.dto.user.resp.ReadingProgressQueryRespDTO;

/**
* @author Lenovo
* @description 针对表【bookshelf(用户书架表)】的数据库操作Service
* @createDate 2026-09-30 20:32:27
*/
public interface BookshelfService extends IService<Bookshelf> {

    PageResult<BookShelfPageRespDTO> pageBookShelfList(BookShelfPageReqDTO bookShelfPageReqDTO);

    BookShelfAddRespDTO addBook2Shelf(BookShelfAddReqDTO bookShelfAddReqDTO);

    void removeBook2Shelf(Long bookId);

    BookShelfSyncRespDTO syncProgress(BookShelfSyncReqDTO bookShelfSyncReqDTO);

    ReadingProgressQueryRespDTO getProgressByBookId(Long bookId);

    void mergeShelf(BookShelfMergeReqDTO bookShelfMergeReqDTO);

    ShelfDTO getShelfByBookId(Long bookId,Long userId);
}
