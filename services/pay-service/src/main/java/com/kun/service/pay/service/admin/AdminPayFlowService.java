package com.kun.service.pay.service.admin;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.common.database.page.PageResult;
import com.kun.service.pay.domain.PayFlow;
import com.kun.service.pay.dto.admin.req.AdminPayFlowPageReqDTO;
import com.kun.service.pay.dto.admin.resp.AdminPayFlowPageRespDTO;

public interface AdminPayFlowService extends IService<PayFlow> {

    PageResult<AdminPayFlowPageRespDTO> queryFlowPage(AdminPayFlowPageReqDTO reqDTO);

    AdminPayFlowPageRespDTO queryFlowDetail(Long id);
}
