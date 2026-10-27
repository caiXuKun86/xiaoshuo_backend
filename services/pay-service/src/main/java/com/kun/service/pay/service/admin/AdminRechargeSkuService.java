package com.kun.service.pay.service.admin;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.common.database.page.PageResult;
import com.kun.service.pay.domain.RechargeSku;
import com.kun.service.pay.dto.admin.req.AdminSkuPageReqDTO;
import com.kun.service.pay.dto.admin.resp.AdminSkuPageRespDTO;

public interface AdminRechargeSkuService extends IService<RechargeSku> {

    PageResult<AdminSkuPageRespDTO> querySkuPage(AdminSkuPageReqDTO reqDTO);

    AdminSkuPageRespDTO querySkuDetail(Long id);
}
