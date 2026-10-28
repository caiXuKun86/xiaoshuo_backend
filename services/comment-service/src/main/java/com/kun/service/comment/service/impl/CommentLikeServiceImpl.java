package com.kun.service.comment.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.service.comment.domain.CommentLike;
import com.kun.service.comment.mapper.CommentLikeMapper;
import com.kun.service.comment.mq.event.CommentLikeUpdateEvent;
import com.kun.service.comment.service.CommentLikeService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @author Lenovo
 * @description 针对表【comment_like(评论点赞记录表)】的数据库操作Service实现
 * @createDate 2026-10-02 19:42:59
 */
@Service
public class CommentLikeServiceImpl extends ServiceImpl<CommentLikeMapper, CommentLike> implements CommentLikeService {


    @Transactional(rollbackFor = Exception.class)
    @Override
    public void batchUpdateLike(Collection<CommentLikeUpdateEvent> batchList) {
        Map<Long, Integer> commentDeltaMap = new HashMap<>();
        // 2. 必须基于去重后的数据进行增量计算！（修复隐患 1）
        for (CommentLikeUpdateEvent event : batchList) {
            int delta = (event.getStatus() != null && event.getStatus() == 1) ? 1 : -1;
            commentDeltaMap.merge(event.getCommentId(), delta, Integer::sum);
        }
        // 3. 【防死锁核心】对明细列表按 (commentId, userId) 严格排序（修复隐患 4）
        List<CommentLikeUpdateEvent> deduplicatedEvents = new ArrayList<>(batchList);
        deduplicatedEvents.sort(Comparator.comparing(CommentLikeUpdateEvent::getCommentId)
                .thenComparing(CommentLikeUpdateEvent::getUserId));
        // 4. 【防死锁核心】过滤并按照 commentId 排序后再批量累加计数（修复隐患 4）
        Map<Long, Integer> validDeltaMap = commentDeltaMap.entrySet().stream()
                .filter(entry -> entry.getValue() != 0)
                .sorted(Map.Entry.comparingByKey()) // 按照 ID 升序排序
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new  // 保持排序顺序
                ));
        if (!deduplicatedEvents.isEmpty()) {
            baseMapper.batchUpsert(deduplicatedEvents);
        }

        if (!validDeltaMap.isEmpty()) {
            baseMapper.batchUpdateLikeCount(validDeltaMap);
        }


    }
}




