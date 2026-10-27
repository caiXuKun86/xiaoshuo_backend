package com.kun.common.core.context;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 当前登录用户信息载体 (下游服务透传)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 用户唯一主键 ID
     */
    private Long userId;

    /**
     * 用户名
     */
    private String userName;
    /**
     * 用户角色
     */
    private String role;

    /**
     * 客户端类型 (user_web / writer_web / admin_web / app)
     */
    private String clientType;




}
