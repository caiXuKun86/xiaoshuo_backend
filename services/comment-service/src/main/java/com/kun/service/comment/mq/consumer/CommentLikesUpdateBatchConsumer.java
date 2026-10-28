package com.kun.service.comment.mq.consumer;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.kun.service.comment.mq.event.CommentLikeUpdateEvent;
import com.kun.service.comment.service.CommentLikeService;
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
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.concurrent.TimeUnit;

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
    private final CommentLikeService commentLikeService;

    private final StringRedisTemplate stringRedisTemplate;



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
        List<String> lockedKeys = new ArrayList<>();

        try {
            // 1. 批次内写折叠去重 (userId + commentId)，保留 eventTime 最新的事件
            Map<String, CommentLikeUpdateEvent> latestEventMap = new HashMap<>();

            for (MessageExt msg : records) {
                String msgKey = msg.getKeys();
                // 兜底防护：如果由于历史遗留导致没有 key，则降级用 msgId 或直接跳过
                if (StrUtil.isBlank(msgKey)) {
                    msgKey = msg.getMsgId();
                }
                // 拼接 Redis Key，【重要】必须带上 CONSUMER_GROUP，防止不同消费组相互影响
                String redisKey = "mq:dedup:" + CONSUMER_GROUP + ":" + msgKey;

                Boolean acquired = stringRedisTemplate.opsForValue().setIfAbsent(redisKey, "1", 24, TimeUnit.HOURS);
                if (Boolean.FALSE.equals(acquired)) {
                    // 加锁失败说明之前已经处理成功（或者是重试的重复消息），直接忽略
                    log.warn("【命中防重】跳过重复消息, Key: {}", msgKey);
                    continue;
                }
                lockedKeys.add(redisKey);
                String body = new String(msg.getBody());
                CommentLikeUpdateEvent event = JSONUtil.toBean(body, CommentLikeUpdateEvent.class);
                if (event == null || event.getUserId() == null || event.getCommentId() == null) {
                    continue;
                }
                String key = event.getUserId() + "_" + event.getCommentId();
                latestEventMap.merge(key, event, (oldVal, newVal) -> {
                    long oldTime = oldVal.getEventTime() != null ? oldVal.getEventTime() : 0L;
                    long newTime = newVal.getEventTime() != null ? newVal.getEventTime() : 0L;
                    return newTime >= oldTime ? newVal : oldVal;
                });
            }
            Collection<CommentLikeUpdateEvent> batchList = latestEventMap.values();

            commentLikeService.batchUpdateLike(batchList);


            log.info("MQ批量落盘成功，原始消息数: {}, 折叠后落盘数: {}", records.size(), batchList.size());

            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        } catch (Throwable t) {
            log.error("消费处理异常，触发稍后重试", t);
            if (CollUtil.isNotEmpty(lockedKeys)) {
                try {
                    stringRedisTemplate.delete(lockedKeys);
                } catch (Exception ex) {
                    log.error("回滚 Redis 防重 Key 失败", ex);
                }
            }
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