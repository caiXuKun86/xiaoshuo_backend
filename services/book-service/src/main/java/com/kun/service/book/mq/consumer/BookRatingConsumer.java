package com.kun.service.book.mq.consumer;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.kun.common.core.constant.RocketMQConstants;
import com.kun.common.redis.constant.RedisKeyConstants;
import com.kun.service.book.mq.event.BookRatingEvent;
import com.kun.service.book.service.user.BookInfoService;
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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class BookRatingConsumer implements MessageListenerConcurrently, InitializingBean, DisposableBean {

    @Value("${rocketmq.namesrv-addr:127.0.0.1:9876}")
    private String namesrvAddr;

    // 当前消费者专属配置
    private static final String CONSUMER_GROUP = RocketMQConstants.BOOK_RATING_UPDATE_CONSUMER_GROUP;
    private static final String TOPIC = RocketMQConstants.COMMENT_TOPIC;
    private static final String TAG = RocketMQConstants.COMMENT_BOOK_RATING_UPDATE_TAG;

    private DefaultMQPushConsumer consumer;
    private final BookInfoService bookInfoService;
    private final StringRedisTemplate stringRedisTemplate;

    // 1. Spring 依赖注入完成后自动执行启动逻辑
    @Override
    public void afterPropertiesSet() throws Exception {
        consumer = new DefaultMQPushConsumer(CONSUMER_GROUP);
        consumer.setNamesrvAddr(namesrvAddr);
        consumer.setVipChannelEnabled(false);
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
            List<BookRatingEvent> batchList = new ArrayList<>();
            for (MessageExt msg : records) {

                String msgKey = msg.getKeys();
                // 兜底防护：如果由于历史遗留导致没有 key，则降级用 msgId 或直接跳过
                if (StrUtil.isBlank(msgKey)) {
                    msgKey = msg.getMsgId();
                }
                // 拼接 Redis Key，【重要】必须带上 CONSUMER_GROUP，防止不同消费组相互影响
                String redisKey = String.format(RedisKeyConstants.MQ_DEDUP_KEY_FORMAT, CONSUMER_GROUP, msgKey);

                Boolean acquired = stringRedisTemplate.opsForValue().setIfAbsent(redisKey, "1", 24, TimeUnit.HOURS);
                if (Boolean.FALSE.equals(acquired)) {
                    // 加锁失败说明之前已经处理成功（或者是重试的重复消息），直接忽略
                    log.warn("【命中防重】跳过重复消息, Key: {}", msgKey);
                    continue;
                }
                lockedKeys.add(redisKey);
                String body = new String(msg.getBody(), StandardCharsets.UTF_8);
                BookRatingEvent event = JSONUtil.toBean(body, BookRatingEvent.class);
                if (event == null || event.getBookId() == null || event.getUpdateScore() == null) {
                    continue;
                }
                batchList.add(event);
            }
            if(CollUtil.isEmpty(batchList)){
                return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;

            }
            bookInfoService.batchUpdateBookRating(batchList);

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


}