package com.kun.service.pay.controller.admin;

import com.kun.common.core.aop.RequireRole;
import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.pay.dto.admin.req.AdminSkuPageReqDTO;
import com.kun.service.pay.dto.admin.resp.AdminSkuPageRespDTO;
import com.kun.service.pay.service.admin.AdminRechargeSkuService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RequireRole
@RestController
@RequestMapping("/pay/admin/sku")
@RequiredArgsConstructor
public class AdminRechargeSkuController {

    private final AdminRechargeSkuService adminRechargeSkuService;

    @GetMapping("/list")
    public Result<PageResult<AdminSkuPageRespDTO>> querySkuPage(AdminSkuPageReqDTO reqDTO) {
        PageResult<AdminSkuPageRespDTO> pageResult = adminRechargeSkuService.querySkuPage(reqDTO);
        return Result.success(pageResult);
    }

    @GetMapping("/{id}")
    public Result<AdminSkuPageRespDTO> querySkuDetail(@PathVariable("id") Long id) {
        AdminSkuPageRespDTO detail = adminRechargeSkuService.querySkuDetail(id);
        return Result.success(detail);
    }
}
