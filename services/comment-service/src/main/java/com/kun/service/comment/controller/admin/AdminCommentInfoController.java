package com.kun.service.comment.controller.admin;


import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.comment.dto.admin.req.AdminCommentInfoPageReqDTO;
import com.kun.service.comment.dto.admin.resp.AdminCommentInfoDetailPageRespDTO;
import com.kun.service.comment.dto.admin.resp.AdminCommentInfoPageRespDTO;
import com.kun.service.comment.service.admin.AdminCommentInfoService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RequiredArgsConstructor
@RestController
@RequestMapping("/comment/admin")
public class AdminCommentInfoController {

    private final AdminCommentInfoService commentInfoService;

    @GetMapping("/list")
    public Result<PageResult<AdminCommentInfoPageRespDTO>> queryCommentInfoPage(AdminCommentInfoPageReqDTO commentInfoPageReqDTO) {
        PageResult<AdminCommentInfoPageRespDTO> result = commentInfoService.queryCommentInfoPage(commentInfoPageReqDTO);
        return Result.success(result);
    }

    @GetMapping("/{commentId}")
    public Result<AdminCommentInfoDetailPageRespDTO> queryCommentInfoDetail(@PathVariable("commentId") Long commentId) {
        AdminCommentInfoDetailPageRespDTO commentInfoDetailPageRespDTO = commentInfoService.queryCommentInfoDetail(commentId);
        return Result.success(commentInfoDetailPageRespDTO);
    }


    @DeleteMapping("/{commentId}")
    public Result<Void> deleteCommentInfo(@PathVariable("commentId") Long commentId){
        commentInfoService.deleteCommentInfo(commentId);
        return Result.success();
    }







}
