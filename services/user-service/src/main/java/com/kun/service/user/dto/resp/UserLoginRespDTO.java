package com.kun.service.user.dto.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserLoginRespDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 用户Id
     */
    private Long userId;

    /**
     * 用户名
     */
    private String userName;

    /**
     * 用户昵称
     */
    private String nickName;

    /**
     * accessToken
     */
    private String accessToken;

    /**
     * refreshToken
     */
    private String refreshToken;

    /**
     * accessToken过期时间 (秒)
     */
    private Long expiresIn;

    /**
     * 是否为认证作家 (0:否 1:是)
     */
    private Integer isWriter;

    /**
     * 用户角色 (user/writer/admin/super)
     */
    private String role;

    /**
     * 当前客户端类型
     */
    private String clientType;
}
