package com.kun.service.comment.service.admin;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.common.database.page.PageResult;
import com.kun.service.comment.domain.CommentInfo;
import com.kun.service.comment.dto.admin.req.CommentInfoPageReqDTO;
import com.kun.service.comment.dto.admin.resp.CommentInfoDetailPageRespDTO;
import com.kun.service.comment.dto.admin.resp.CommentInfoPageRespDTO;

/**
 * @author Lenovo
 * @description 针对表【comment_info(评论互动主表)】的数据库操作Service
 * @createDate 2026-10-02 19:42:59
 */
public interface CommentInfoService extends IService<CommentInfo> {


    PageResult<CommentInfoPageRespDTO> queryCommentInfoPage(CommentInfoPageReqDTO commentInfoPageReqDTO);

    CommentInfoDetailPageRespDTO queryCommentInfoDetail(Long commentId);



    void deleteCommentInfo(Long commentId);

}
