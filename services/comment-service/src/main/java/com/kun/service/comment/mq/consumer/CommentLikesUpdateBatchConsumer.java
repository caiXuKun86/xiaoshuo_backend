package com.kun.service.comment.mq.consumer;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.json.JSONUtil;
import com.kun.service.comment.mapper.CommentLikeMapper;
import com.kun.service.comment.mq.event.CommentLikeUpdateEvent;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class CommentLikesUpdateBatchConsumer implements MessageListenerConcurrently, InitializingBean, DisposableBean {

    @Value("${rocketmq.namesrv-addr:127.0.0.1:9876}")
    private String namesrvAddr;

    // 当前消费者专属配置
    private static final String CONSUMER_GROUP = "comment-commentLike-update-consumer-group";
    private static final String TOPIC = "comment-topic";
    private static final String TAG = "tag-commentLike-update";

    private DefaultMQPushConsumer consumer;
    private final TransactionTemplate transactionTemplate;
    private final CommentLikeMapper commentLikeMapper;


    // 1. Spring 依赖注入完成后自动执行启动逻辑
    @Override
    public void afterPropertiesSet() throws Exception {
        consumer = new DefaultMQPushConsumer(CONSUMER_GROUP);
        consumer.setNamesrvAddr(namesrvAddr);
        consumer.subscribe(TOPIC, TAG);

        // 设置并发线程数
        consumer.setConsumeThreadMin(20);
        consumer.setConsumeThreadMax(20);

        // 设置批量拉取与批量消费
        consumer.setPullBatchSize(32);
        consumer.setConsumeMessageBatchMaxSize(32);

        // 关键：把当前实例 (this) 直接传给监听器
        consumer.registerMessageListener(this);

        consumer.start();
        log.info("【消费者已启动】Topic: {}, Group: {}", TOPIC, CONSUMER_GROUP);
    }

    // 2. 核心业务消费逻辑（原生支持 List<MessageExt> 批量处理）
    @Override
    public ConsumeConcurrentlyStatus consumeMessage(List<MessageExt> records, ConsumeConcurrentlyContext context) {
        log.info("【收到新消息】数量: {}", records.size());
        if (CollUtil.isEmpty(records)) {
            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        }

        try {
            // 1. 批次内写折叠去重 (userId + commentId)，保留 eventTime 最新的事件
            Map<String, CommentLikeUpdateEvent> latestEventMap = new HashMap<>();

            for (MessageExt messageExt : records) {
                String body = new String(messageExt.getBody());
                CommentLikeUpdateEvent event = JSONUtil.toBean(body, CommentLikeUpdateEvent.class);
                String key = event.getUserId() + "_" + event.getCommentId();
                latestEventMap.merge(key, event, (oldVal, newVal) -> {
                    long oldTime = oldVal.getEventTime() != null ? oldVal.getEventTime() : 0L;
                    long newTime = newVal.getEventTime() != null ? newVal.getEventTime() : 0L;
                    return newTime >= oldTime ? newVal : oldVal;
                });
            }
            // 2. 必须基于去重后的数据进行增量计算！（修复隐患 1）
            Map<Long, Integer> commentDeltaMap = new HashMap<>();
            for (CommentLikeUpdateEvent event : latestEventMap.values()) {
                int delta = (event.getStatus() != null && event.getStatus() == 1) ? 1 : -1;
                commentDeltaMap.merge(event.getCommentId(), delta, Integer::sum);
            }
            // 3. 【防死锁核心】对明细列表按 (commentId, userId) 严格排序（修复隐患 4）
            List<CommentLikeUpdateEvent> deduplicatedEvents = new ArrayList<>(latestEventMap.values());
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
            transactionTemplate.executeWithoutResult(status->{
                if (!deduplicatedEvents.isEmpty()) {
                    commentLikeMapper.batchUpsert(deduplicatedEvents);
                }

                if (!validDeltaMap.isEmpty()) {
                    commentLikeMapper.batchUpdateLikeCount(validDeltaMap);
                }

            });



            log.info("MQ批量落盘成功，原始消息数: {}, 折叠后落盘数: {}", records.size(), deduplicatedEvents.size());

            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        } catch (Throwable t) {
            log.error("消费处理异常，触发稍后重试", t);
            return ConsumeConcurrentlyStatus.RECONSUME_LATER;
        }
    }

    // 3. 应用关闭时平滑停机
    @Override
    public void destroy() {
        if (consumer != null) {
            consumer.shutdown();
            log.info("【消费者已平滑关闭】Group: {}", CONSUMER_GROUP);
        }
    }


    @Data
    @AllArgsConstructor
    private static class RatingDelta {
        private Integer totalScoreDelta;
        private Integer ratingCountDelta;

        public void addScore(int score) {
            this.totalScoreDelta += score;
        }

        public void incrementCount() {
            this.ratingCountDelta += 1;
        }
    }
}