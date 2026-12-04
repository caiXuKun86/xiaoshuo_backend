package com.kun.service.comment.controller.admin;


import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.comment.dto.admin.req.CommentInfoPageReqDTO;
import com.kun.service.comment.dto.admin.resp.CommentInfoDetailPageRespDTO;
import com.kun.service.comment.dto.admin.resp.CommentInfoPageRespDTO;
import com.kun.service.comment.service.admin.CommentInfoService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RequiredArgsConstructor
@RestController("adminCommentInfoController")
@RequestMapping("/comment/admin")
public class CommentInfoController {

    private final CommentInfoService commentInfoService;

    @GetMapping("/list")
    public Result<PageResult<CommentInfoPageRespDTO>> queryCommentInfoPage(CommentInfoPageReqDTO commentInfoPageReqDTO) {
        PageResult<CommentInfoPageRespDTO> result = commentInfoService.queryCommentInfoPage(commentInfoPageReqDTO);
        return Result.success(result);
    }

    @GetMapping("/{commentId}")
    public Result<CommentInfoDetailPageRespDTO> queryCommentInfoDetail(@PathVariable("commentId") Long commentId) {
        CommentInfoDetailPageRespDTO commentInfoDetailPageRespDTO = commentInfoService.queryCommentInfoDetail(commentId);
        return Result.success(commentInfoDetailPageRespDTO);
    }


    @DeleteMapping("/{commentId}")
    public Result<Void> deleteCommentInfo(@PathVariable("commentId") Long commentId){
        commentInfoService.deleteCommentInfo(commentId);
        return Result.success();
    }







}
