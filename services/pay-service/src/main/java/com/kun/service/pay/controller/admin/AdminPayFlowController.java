package com.kun.service.pay.controller.admin;

import com.kun.common.core.aop.RequireRole;
import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.pay.dto.admin.req.AdminPayFlowPageReqDTO;
import com.kun.service.pay.dto.admin.resp.AdminPayFlowPageRespDTO;
import com.kun.service.pay.service.admin.AdminPayFlowService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RequireRole
@RestController
@RequestMapping("/pay/admin/flow")
@RequiredArgsConstructor
public class AdminPayFlowController {

    private final AdminPayFlowService adminPayFlowService;

    @GetMapping("/list")
    public Result<PageResult<AdminPayFlowPageRespDTO>> queryFlowPage(AdminPayFlowPageReqDTO reqDTO) {
        PageResult<AdminPayFlowPageRespDTO> pageResult = adminPayFlowService.queryFlowPage(reqDTO);
        return Result.success(pageResult);
    }

    @GetMapping("/{id}")
    public Result<AdminPayFlowPageRespDTO> queryFlowDetail(@PathVariable("id") Long id) {
        AdminPayFlowPageRespDTO detail = adminPayFlowService.queryFlowDetail(id);
        return Result.success(detail);
    }
}
