package com.kun.service.pay.dto.admin.req;

import com.kun.common.database.page.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class AdminSkuPageReqDTO extends PageRequest {
    private String name;
    private String skuCode;
    private Integer skuType;
    private Integer status;
}
