package com.kun.service.book.service.user;

import com.kun.service.book.domain.Author;
import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.service.book.dto.user.req.AuthorRegisterReqDTO;
import com.kun.service.book.dto.user.resp.AuthorDetailQueryRespDTO;
import com.kun.service.book.dto.user.resp.AuthorRegisterRespDTO;

/**
* @author Lenovo
* @description 针对表【author(作家/笔名表)】的数据库操作Service
* @createDate 2026-09-25 10:39:19
*/
public interface AuthorService extends IService<Author> {

    AuthorDetailQueryRespDTO queryBookDetailById(Long id);

    AuthorRegisterRespDTO registerAuthor(AuthorRegisterReqDTO authorRegisterReqDTO);
}
