package com.kun.api.dto.user;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 跨服务用户积分变更传输对象
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserAssetsUpdateDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    /**
     * 用户Id
     */
    private Long userId;
    /**
     * 积分变化
     */
    private Integer balanceChange;
    /**
     * 变动类型
     */
    private Integer changeType;
    /**
     * 关联业务Id
     */
    private Long bizId;
    /**
     * 关联订单号
     */
    private String orderNo;
    /**
     * 明细
     */
    private String title;



    private Integer vipDays;


}
