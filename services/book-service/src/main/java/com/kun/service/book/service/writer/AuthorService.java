package com.kun.service.book.service.writer;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.service.book.domain.Author;
import com.kun.service.book.dto.writer.req.AuthorUpdateRespDTO;
import com.kun.service.book.dto.writer.resp.AuthorProfileRespDTO;

/**
 * @author Lenovo
 * @description 针对表【author(作家/笔名表)】的数据库操作Service
 * @createDate 2026-09-25 10:39:19
 */
public interface AuthorService extends IService<Author> {


    AuthorProfileRespDTO queryWriterProfile();

    void updateWriterProfile(AuthorUpdateRespDTO authorUpdateRespDTO);
}
