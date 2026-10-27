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
public class AdminPayFlowPageRespDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String flowNo;
    private String orderNo;
    private Long userId;
    private Integer payChannel;
    private String payChannelDesc;
    private String channelTradeNo;
    private Integer payAmount;
    private BigDecimal payAmountYuan;
    private String payerAccount;
    private Integer flowStatus;
    private String flowStatusDesc;
    private LocalDateTime callbackTime;
    private String notifyPayload;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
