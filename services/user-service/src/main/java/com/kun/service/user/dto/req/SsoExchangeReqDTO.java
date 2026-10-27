package com.kun.service.user.dto.req;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 跨端 SSO Ticket 换取 Token 请求参数
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SsoExchangeReqDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 一次性跨端单点登录 Ticket
     */
    private String ticket;

    /**
     * 目标客户端类型 (如 writer_web, admin_web 等)
     */
    private String targetClientType;
}
