package com.kun.service.book.mq.consumer;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.json.JSONUtil;
import com.kun.common.core.constant.RocketMQConstants;
import com.kun.service.book.mq.event.BookClickEvent;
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
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Slf4j
@Component
@RequiredArgsConstructor
public class BookClickConsumer implements MessageListenerConcurrently, InitializingBean, DisposableBean {

    @Value("${rocketmq.namesrv-addr:127.0.0.1:9876}")
    private String namesrvAddr;

    // 当前消费者专属配置
    private static final String CONSUMER_GROUP = RocketMQConstants.BOOK_CLICK_CONSUMER_GROUP;
    private static final String TOPIC = RocketMQConstants.BOOK_TOPIC;
    private static final String TAG = RocketMQConstants.BOOK_CLICK_TAG;

    private DefaultMQPushConsumer consumer;
    private final BookInfoService bookInfoService;

    // 1. Spring 依赖注入完成后自动执行启动逻辑
    @Override
    public void afterPropertiesSet() throws Exception {
        consumer = new DefaultMQPushConsumer(CONSUMER_GROUP);
        consumer.setNamesrvAddr(namesrvAddr);
        consumer.setVipChannelEnabled(false);
        consumer.subscribe(TOPIC, TAG);

        // 设置并发线程数
        consumer.setConsumeThreadMin(32);
        consumer.setConsumeThreadMax(32);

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
            Map<Long, Integer> countMap = new TreeMap<>();
            for (MessageExt messageExt : records) {
                String body = new String(messageExt.getBody());
                BookClickEvent event = JSONUtil.toBean(body, BookClickEvent.class);
                if (event == null || event.getBookId() == null) {
                    continue; // 过滤空消息/脏数据，防止 NPE
                }

                // 如果已存在，比较时间，保留更新的那条
                countMap.merge(event.getBookId(), 1, Integer::sum);
            }

            if (CollUtil.isEmpty(countMap)) {
                return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
            }
            // MyBatis-Plus 会对参数 Map 调用 containsKey(String)，直接传 TreeMap<Long, Integer> 会触发 ClassCastException
            bookInfoService.updateBookClickBatch(new LinkedHashMap<>(countMap));


            log.info("MQ批量落盘成功，原始消息数: {}, 折叠后落盘数: {}", records.size(), countMap.size());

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


}