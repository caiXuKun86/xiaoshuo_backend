package com.kun.common.core.constant;

/**
 * RocketMQ Topic、Tag 与 Consumer Group 全局常量定义
 * 按业务服务划分，统一采用小写中划线 (kebab-case) 命名规范
 */
public interface RocketMQConstants {

    // ==================== 通用发送/延迟配置 ====================
    /**
     * 同步发送消息默认超时时间 (毫秒)
     */
    long DEFAULT_SEND_TIMEOUT_MS = 2000L;

    /**
     * 支付订单超时延迟关单时间 (秒，15分钟)
     */
    int PAY_ORDER_TIMEOUT_DELAY_SECONDS = 15 * 60;

    // ==================== 1. 图书服务 (Book Service) ====================
    /**
     * 图书服务 Topic (Producer: book-service)
     */
    String BOOK_TOPIC = "book-topic";

    /**
     * 图书点击量上报 Tag (Producer: book-service -> Consumer: book-service)
     */
    String BOOK_CLICK_TAG = "tag-book-click";

    /**
     * 图书点击量消费组 (Consumer: book-service)
     */
    String BOOK_CLICK_CONSUMER_GROUP = "book-click-consumer-group";

    /**
     * 图书收藏数更新消费组 (Consumer: book-service, 订阅 {@link #SHELF_TOPIC})
     */
    String BOOK_COLLECT_UPDATE_CONSUMER_GROUP = "book-collect-update-consumer-group";

    /**
     * 图书评分汇总更新消费组 (Consumer: book-service, 订阅 {@link #COMMENT_TOPIC})
     */
    String BOOK_RATING_UPDATE_CONSUMER_GROUP = "book-rating-update-consumer-group";

    // ==================== 2. 书架服务 (Shelf Service) ====================
    /**
     * 书架服务 Topic (Producer: shelf-service)
     */
    String SHELF_TOPIC = "shelf-topic";

    /**
     * 书架收藏变更 Tag (Producer: shelf-service -> Consumer: book-service)
     */
    String SHELF_BOOK_COLLECT_UPDATE_TAG = "tag-book-collect-update";

    /**
     * 阅读进度异步同步 Tag (Producer: shelf-service -> Consumer: shelf-service)
     */
    String SHELF_PROGRESS_SYNC_TAG = "tag-progress-sync";

    /**
     * 阅读进度批量同步消费组 (Consumer: shelf-service)
     */
    String SHELF_PROGRESS_SYNC_CONSUMER_GROUP = "shelf-progress-sync-consumer-group";

    // ==================== 3. 评论服务 (Comment Service) ====================
    /**
     * 评论服务 Topic (Producer: comment-service)
     */
    String COMMENT_TOPIC = "comment-topic";

    /**
     * 图书评分变更 Tag (Producer: comment-service -> Consumer: book-service)
     */
    String COMMENT_BOOK_RATING_UPDATE_TAG = "tag-book-rating-update";

    /**
     * 评论点赞变更 Tag (Producer: comment-service -> Consumer: comment-service)
     */
    String COMMENT_LIKE_UPDATE_TAG = "tag-comment-like-update";

    /**
     * 评论点赞批量落盘消费组 (Consumer: comment-service)
     */
    String COMMENT_LIKE_UPDATE_CONSUMER_GROUP = "comment-like-update-consumer-group";

    // ==================== 4. 支付服务 (Pay Service) ====================
    /**
     * 支付服务 Topic (Producer: pay-service)
     */
    String PAY_TOPIC = "pay-topic";

    /**
     * 支付订单超时关单延迟消息 Tag (Producer: pay-service -> Consumer: pay-service)
     */
    String PAY_ORDER_TIMEOUT_TAG = "tag-order-timeout";

    /**
     * 支付订单支付成功通知 Tag (Producer: pay-service -> Consumer: user-service)
     */
    String PAY_ORDER_SUCCESS_TAG = "tag-order-pay-success";

    /**
     * 支付超时关单消费组 (Consumer: pay-service)
     */
    String PAY_ORDER_CLOSE_CONSUMER_GROUP = "pay-order-close-consumer-group";

    // ==================== 5. 用户服务 (User Service) ====================
    /**
     * 用户资产充值到账消费组 (Consumer: user-service, 订阅 {@link #PAY_TOPIC})
     */
    String USER_ASSET_UPDATE_CONSUMER_GROUP = "user-asset-update-consumer-group";
}
