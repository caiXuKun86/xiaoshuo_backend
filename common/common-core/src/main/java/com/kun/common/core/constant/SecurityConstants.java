package com.kun.common.core.constant;

/**
 * 网关与安全鉴权请求头常量规范
 */
public interface SecurityConstants {


    /**
     * 用户认证凭据请求头 (JWT)
     */
    String HEADER_AUTHORIZATION = "Authorization";

    /**
     * JWT 前缀
     */
    String TOKEN_PREFIX = "Bearer ";

    /**
     * 网关向下游透传的用户主键 ID 请求头
     */
    String HEADER_USER_ID = "X-User-Id";

    /**
     * 网关向下游透传的用户角色权限请求头
     */
    String HEADER_USER_ROLE = "X-User-Role";

    /**
     * 客户端类型请求头 (user_web, writer_web, admin_web, app 等)
     */
    String HEADER_CLIENT_TYPE = "X-Client-Type";

    /**
     * 默认客户端类型 (读者 Web 端)
     */
    String DEFAULT_CLIENT_TYPE = "user_web";

    /**
     * 作家客户端类型
     */
    String WRITER_CLIENT_TYPE = "writer_web";

    /**
     * 管理后台客户端类型
     */
    String ADMIN_CLIENT_TYPE = "admin_web";

    /**
     * 用户访问令牌 Key 模板: user:token:{clientType}:{userId}
     */
    String REDIS_USER_TOKEN_KEY_FORMAT = "user:token:%s:%s";

    /**
     * 用户双 Token 刷新凭据 Key 模板: user:refresh_token:{clientType}:{userId}
     */
    String REDIS_USER_REFRESH_TOKEN_KEY_FORMAT = "user:refresh_token:%s:%s";

    /**
     * 用户全端访问令牌 Key 匹配通配符: user:token:*:{userId}
     */
    String REDIS_USER_ALL_TOKEN_PATTERN = "user:token:*:%s";

    /**
     * 用户全端双 Token 刷新凭据匹配通配符: user:refresh_token:*:{userId}
     */
    String REDIS_USER_ALL_REFRESH_TOKEN_PATTERN = "user:refresh_token:*:%s";


    /**
     * 全链路日志追踪 ID 请求头
     */
    String HEADER_TRACE_ID = "X-Trace-Id";

    /**
     * 防重幂等键请求头
     */
    String HEADER_IDEMPOTENT_KEY = "X-Idempotent-Key";

    /**
     * 人机验证验签 Ticket
     */
    String HEADER_CAPTCHA_TICKET = "X-Captcha-Ticket";
}
