package com.kun.service.book.service.admin;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.common.database.page.PageResult;
import com.kun.service.book.domain.BookInfo;
import com.kun.service.book.dto.admin.req.BookInfoPageReqDTO;
import com.kun.service.book.dto.admin.resp.BookInfoDashboardRespDTO;
import com.kun.service.book.dto.admin.resp.BookInfoDetailRespDTO;
import com.kun.service.book.dto.admin.resp.BookInfoPageRespDTO;

/**
* @author Lenovo
* @description 针对表【book_info(图书信息主表)】的数据库操作Service
* @createDate 2026-09-25 10:39:19
*/
public interface BookInfoService extends IService<BookInfo> {


    PageResult<BookInfoPageRespDTO> queryBookInfoPage(BookInfoPageReqDTO bookInfoPageReqDTO);

    BookInfoDetailRespDTO queryBookInfoDetail(Long bookId);

    void patchBookInfoStatus(Long bookId, Integer status);

    void deleteBookInfo(Long bookId);

    BookInfoDashboardRespDTO queryBookInfoDashboard();
}
