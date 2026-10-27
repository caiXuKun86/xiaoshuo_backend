package com.kun.service.pay.service.admin;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.common.database.page.PageResult;
import com.kun.service.pay.domain.PayOrder;
import com.kun.service.pay.dto.admin.req.AdminPayOrderPageReqDTO;
import com.kun.service.pay.dto.admin.resp.AdminPayOrderPageRespDTO;

public interface AdminPayOrderService extends IService<PayOrder> {

    PageResult<AdminPayOrderPageRespDTO> queryOrderPage(AdminPayOrderPageReqDTO reqDTO);

    AdminPayOrderPageRespDTO queryOrderDetail(Long id);
}
