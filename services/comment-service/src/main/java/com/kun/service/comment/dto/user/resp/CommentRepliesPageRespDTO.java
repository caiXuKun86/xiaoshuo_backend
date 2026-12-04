package com.kun.service.comment.dto.user.resp;

import com.baomidou.mybatisplus.annotation.TableId;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CommentRepliesPageRespDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId
    private Long id;

    /**
     * 所属图书 ID
     */
    private Long bookId;

    /**
     * 发评人用户 ID
     */
    private Long userId;

    /**
     * 发评人昵称 (冗余快照，避免高频联表查询 user)
     */
    private String userNickname;

    /**
     * 发评人头像 URL (冗余快照，列表秒级渲染)
     */
    private String userAvatar;


    /**
     * 顶级根评论 ID (0:本身即是根评论；>0:楼中楼子评论，二级树核心字段)
     */
    private Long rootId;

    /**
     * 被回复的目标评论 ID (直接回复根评论即等于 root_id，多层回复即等于被回复的那条子评论 ID)
     */
    private Long parentId;

    /**
     * 被回复人的用户 ID (0 表示直接发表)
     */
    private Long replyToUserId;

    /**
     * 被回复人的昵称 (冗余快照，前台渲染"回复 @某某：")
     */
    private String replyToNickname;

    /**
     * 评论文本内容 (已过敏感词过滤)
     */
    private String content;

    /**
     * 点赞总数 (Redis 异步定时批量回写)
     */
    private Integer likeCount;

    /**
     * 楼中楼回复总数 (仅 root_id = 0 的根评论维护)
     */
    private Integer replyCount;

    private Boolean isLiked;

    private LocalDateTime createTime;


}

