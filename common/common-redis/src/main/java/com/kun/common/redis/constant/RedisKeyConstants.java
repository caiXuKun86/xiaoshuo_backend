package com.kun.common.redis.constant;

/**
 * 全局 Redis 键名前缀规范常量
 * 严格对应系统架构设计与各微服务高频缓存场景
 */
public final class RedisKeyConstants {

    private RedisKeyConstants() {
    }

    /**
     * 基础分隔符
     */
    public static final String SPLIT = ":";

    // ==================== 1. API 网关 (Gateway) ====================
    /**
     * 网关 IP 令牌桶限流 Key: gateway:rate_limit:ip:{ip}
     */
    public static final String GATEWAY_IP_RATE_LIMIT_PREFIX = "gateway:rate_limit:ip:";


    // ==================== 2. 用户与资产服务 (User Service) ====================
    /**
     * 用户访问令牌 Key: user:token:{userId} (旧单端兼容)
     */
    public static final String USER_TOKEN_PREFIX = "user:token:";

    /**
     * 用户双 Token 刷新凭据 Key: user:refresh_token:{userId} (旧单端兼容)
     */
    public static final String USER_REFRESH_TOKEN_PREFIX = "user:refresh_token:";

    /**
     * 多端用户访问令牌 Key 模板: user:token:{clientType}:{userId}
     */
    public static final String USER_TOKEN_KEY_FORMAT = "user:token:%s:%s";

    /**
     * 多端用户双 Token 刷新凭据 Key 模板: user:refresh_token:{clientType}:{userId}
     */
    public static final String USER_REFRESH_TOKEN_KEY_FORMAT = "user:refresh_token:%s:%s";

    /**
     * 用户全端访问令牌 Key 匹配通配符: user:token:*:{userId}
     */
    public static final String USER_ALL_TOKEN_PATTERN = "user:token:*:%s";

    /**
     * 用户全端刷新凭据 Key 匹配通配符: user:refresh_token:*:{userId}
     */
    public static final String USER_ALL_REFRESH_TOKEN_PATTERN = "user:refresh_token:*:%s";

    public static String buildUserTokenKey(String clientType, Long userId) {
        return String.format(USER_TOKEN_KEY_FORMAT, clientType, userId);
    }

    public static String buildUserRefreshTokenKey(String clientType, Long userId) {
        return String.format(USER_REFRESH_TOKEN_KEY_FORMAT, clientType, userId);
    }

    /**
     * 跨端单点登录一次性 Ticket Key 前缀: sso:ticket:{ticket}
     */
    public static final String SSO_TICKET_PREFIX = "sso:ticket:";

    /**
     * 每日连续签到打卡 BitMap Key: user:signin:{userId}:{yyyyMM}
     */
    public static final String USER_SIGNIN_BITMAP_PREFIX = "user:signin:%s:%s";



    // ==================== 3. 图书与内容服务 (Book Service) ====================
    /**
     * 图书分类缓存 Key: cache:book:category
     */
    public static final String CACHE_BOOK_CATEGORY = "cache:book:category";
    /**
     * 图书章节目录树缓存 Key: cache:book:catalog:{bookId}:{sortOrder}
     */
    public static final String CACHE_BOOK_CATALOG = "cache:book:catalog:%s:%s";
    /**
     * 图书基础元数据缓存 Key: cache:book:info:{bookId}
     */
    public static final String BOOK_INFO_PREFIX = "cache:book:info:%s";

    /**
     * 章节最新 20 章热门正文缓存 Key: book:chapter:content:{chapterId}
     */
    public static final String BOOK_CHAPTER_CONTENT_PREFIX = "book:chapter:content:";

    /**
     * 图书分页元数据缓存 Key: cache:book:list:{hash}
     */
    public static final String CACHE_BOOK_PAGE = "cache:book:list:%s";


    /**
     * 积分兑换章节分布式锁 lock:chapter:exchange:{userId}:{chapterId}
     */
    public static final String LOCK_EXCHANGE_CHAPTER="lock:chapter:exchange:%s:%s";

    // ==================== 4. 进度与书架服务 (Shelf Service) ====================
    /**
     * 跨端高频阅读进度实时缓存 (防抖打点暂存) HashKey: shelf:progress:{userId} Filed: bookId
     */
    public static final String SHELF_PROGRESS_PREFIX = "shelf:progress:%s";


    // ==================== 5. 互动评论服务 (Comment Service) ====================

    /**
     * 书籍评分分布式锁 "lock:comment:rating:{userId}:{bookId}"
     */
    public static final String LOCK_COMMENT_RATING = "lock:comment:rating:%s:%s";

    /**
     * 评论点赞去重与计数 Set: comment:likes:{commentId}
     */
    public static final String COMMENT_LIKE_SET_PREFIX = "comment:likes:%s";

    /**
     * 评论点赞计数 HASH: comment:likes:count (field comment_id , value: count)
     */
    public static final String COMMENT_LIKES_COUNT_PREFIX = "comment:likes:count";

    /**
     * 段评气泡聚合统计 Hash: chapter:paragraph_comments:{chapterId} (field: paragraph_index, value: count)
     */
    public static final String COMMENT_PARA_STAT_PREFIX = "chapter:paragraph_comments:%s";

    /**
     * 用户发评冷却限制 Key: comment:cooldown:{userId}
     */
    public static final String COMMENT_COOLDOWN_PREFIX = "comment:cooldown:%s";

    // ==================== 6. 交易支付服务 (Pay Service) ====================
    /**
     * 充值下单防重分布式锁 Key: pay:lock:order:{idempotentKey}
     */
    public static final String PAY_ORDER_LOCK_PREFIX = "pay:lock:order:";

    /**
     * 支付成功业务操作分布式锁 Key: lock:pay:order:complete:{orderNo}
     */
    public static final String LOCK_PAY_ORDER_COMPLETE = "lock:pay:order:complete:%s";

    /**
     * 控制对同一笔订单查询支付宝的频次 Key: pay:query:throttle:{orderNo}
     */
    public static final String RATE_PAY_QUERY_ORDER = "pay:query:throttle:%s";



    // ==================== 7. 搜索与榜单服务 (Search Service) ====================
    /**
     * 全网热搜词加权排序 ZSet: search:hot_words
     */
    public static final String SEARCH_HOT_WORDS_ZSET = "search:hot_words";

    /**
     * 新书榜榜单 ZSet: search:rank:1
     */
    public static final String RANK_NEW_BOOKS = "search:rank:1";
    /**
     * 完本榜榜单 ZSet: search:rank:2
     */
    public static final String RANK_COMPLETED = "search:rank:2";



}
