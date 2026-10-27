package com.kun.service.pay.dto.admin.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AdminPayOrderPageRespDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String orderNo;
    private Long userId;
    private Long skuId;
    private Integer skuType;
    private String skuTypeDesc;
    private String skuName;
    private Integer orderAmount;
    private Integer payAmount;
    private BigDecimal orderAmountYuan;
    private BigDecimal payAmountYuan;
    private Integer pointsAmount;
    private Integer extraPoints;
    private Integer vipDays;
    private Integer payChannel;
    private String payChannelDesc;
    private Integer orderStatus;
    private String orderStatusDesc;
    private LocalDateTime expireTime;
    private LocalDateTime paySuccessTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
