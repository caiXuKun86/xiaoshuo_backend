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
public class AdminSkuPageRespDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String skuCode;
    private String name;
    private Integer skuType;
    private String skuTypeDesc;
    private Integer originalPrice;
    private Integer actualPrice;
    private BigDecimal originalPriceYuan;
    private BigDecimal actualPriceYuan;
    private Integer pointsAmount;
    private Integer extraPoints;
    private Integer vipDays;
    private String badgeTag;
    private Integer sort;
    private Integer status;
    private String statusDesc;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
