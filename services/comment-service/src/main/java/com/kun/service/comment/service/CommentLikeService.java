package com.kun.service.comment.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.service.comment.domain.CommentLike;
import com.kun.service.comment.mq.event.CommentLikeUpdateEvent;

import java.util.Collection;

/**
* @author Lenovo
* @description 针对表【comment_like(评论点赞记录表)】的数据库操作Service
* @createDate 2026-10-02 19:42:59
*/
public interface CommentLikeService extends IService<CommentLike> {

    void batchUpdateLike(Collection<CommentLikeUpdateEvent> batchList);
}
