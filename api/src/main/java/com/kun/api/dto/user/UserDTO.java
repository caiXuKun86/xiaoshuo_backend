package com.kun.api.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户跨服务传输基础信息 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "跨服务用户基础信息传输对象")
public class UserDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户主键 ID
     */
    private Long id;

    /**
     * 登录用户名
     */
    private String username;


    /**
     * 用户昵称 (展示用)
     */
    private String nickName;

    /**
     * 头像 OSS 地址
     */
    private String avatar;

    /**
     * 性别 (0:未知 1:男 2:女)
     */
    private Integer gender;

    /**
     * 账户可用积分余额 (兑换章节，无符号禁止为负)
     */
    private Integer pointBalance;

    /**
     * VIP 标识冗余 (0:非VIP 1:VIP)
     */
    private Integer isVip;

    /**
     * VIP 会员到期时间
     */
    private LocalDateTime vipExpireTime;

    /**
     * 是否为认证作家 (0:否 1:是)
     */
    private Integer isWriter;

    /**
     * 权限角色 (user/writer/admin/super)
     */
    private String role;

    /**
     * 个人专属邀请码
     */
    private String invitationCode;
}
