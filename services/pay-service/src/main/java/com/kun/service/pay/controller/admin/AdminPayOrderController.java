package com.kun.service.pay.controller.admin;

import com.kun.common.core.aop.RequireRole;
import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.pay.dto.admin.req.AdminPayOrderPageReqDTO;
import com.kun.service.pay.dto.admin.resp.AdminPayOrderPageRespDTO;
import com.kun.service.pay.service.admin.AdminPayOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RequireRole
@RestController
@RequestMapping("/pay/admin/order")
@RequiredArgsConstructor
public class AdminPayOrderController {

    private final AdminPayOrderService adminPayOrderService;

    @GetMapping("/list")
    public Result<PageResult<AdminPayOrderPageRespDTO>> queryOrderPage(AdminPayOrderPageReqDTO reqDTO) {
        PageResult<AdminPayOrderPageRespDTO> pageResult = adminPayOrderService.queryOrderPage(reqDTO);
        return Result.success(pageResult);
    }

    @GetMapping("/{id}")
    public Result<AdminPayOrderPageRespDTO> queryOrderDetail(@PathVariable("id") Long id) {
        AdminPayOrderPageRespDTO detail = adminPayOrderService.queryOrderDetail(id);
        return Result.success(detail);
    }
}
