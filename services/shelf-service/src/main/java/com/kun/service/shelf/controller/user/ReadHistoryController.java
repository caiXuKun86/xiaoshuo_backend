package com.kun.service.shelf.controller.user;

import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.shelf.dto.user.req.ReadHistoryPageReqDTO;
import com.kun.service.shelf.dto.user.resp.ReadHistoryPageRespDTO;
import com.kun.service.shelf.service.user.ReadHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/shelf/history")
@RequiredArgsConstructor
public class ReadHistoryController {

    private final ReadHistoryService readHistoryService;

    @GetMapping
    public Result<PageResult<ReadHistoryPageRespDTO>> pageReadHistory(ReadHistoryPageReqDTO readHistoryPageReqDTO) {
        PageResult<ReadHistoryPageRespDTO> pageResult = readHistoryService.pageReadHistory(readHistoryPageReqDTO);
        return Result.success(pageResult);
    }

    @DeleteMapping("/clear")
    public Result<Void> clearReadHistory(@RequestParam(value = "bookIds",required = false) List<Long> bookIds) {
        readHistoryService.clearReadHistory(bookIds);
        return Result.success();

    }

}
