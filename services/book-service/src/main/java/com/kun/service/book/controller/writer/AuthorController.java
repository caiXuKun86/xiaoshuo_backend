package com.kun.service.book.controller.writer;

import com.kun.common.core.result.Result;
import com.kun.service.book.dto.writer.req.AuthorUpdateRespDTO;
import com.kun.service.book.dto.writer.resp.AuthorProfileRespDTO;
import com.kun.service.book.service.writer.AuthorService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController("writerAuthorController")
@RequestMapping("/book/writer")
@RequiredArgsConstructor
public class AuthorController {

    private final AuthorService authorService;


    @GetMapping("/profile")
    public Result<AuthorProfileRespDTO> queryWriterProfile() {
        AuthorProfileRespDTO authorProfileRespDTO = authorService.queryWriterProfile();

        return Result.success(authorProfileRespDTO);
    }

    @PutMapping("/profile")
    public Result<Void> updateWriterProfile(@RequestBody AuthorUpdateRespDTO authorUpdateRespDTO) {
        authorService.updateWriterProfile(authorUpdateRespDTO);
        return Result.success();

    }

}
