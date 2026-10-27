package com.kun.service.pay.dto.admin.req;

import com.kun.common.database.page.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class AdminPayFlowPageReqDTO extends PageRequest {
    private String flowNo;
    private String orderNo;
    private Long userId;
    private String channelTradeNo;
    private Integer payChannel;
    private Integer flowStatus;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}
