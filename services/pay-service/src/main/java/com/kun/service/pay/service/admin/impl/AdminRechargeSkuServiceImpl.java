package com.kun.service.pay.service.admin.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.enums.SkuStatusEnum;
import com.kun.common.core.enums.SkuTypeEnum;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.database.page.PageResult;
import com.kun.service.pay.domain.RechargeSku;
import com.kun.service.pay.dto.admin.req.AdminSkuPageReqDTO;
import com.kun.service.pay.dto.admin.resp.AdminSkuPageRespDTO;
import com.kun.service.pay.mapper.RechargeSkuMapper;
import com.kun.service.pay.service.admin.AdminRechargeSkuService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
public class AdminRechargeSkuServiceImpl extends ServiceImpl<RechargeSkuMapper, RechargeSku> implements AdminRechargeSkuService {

    @Override
    public PageResult<AdminSkuPageRespDTO> querySkuPage(AdminSkuPageReqDTO reqDTO) {
        LambdaQueryWrapper<RechargeSku> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper
                .like(StrUtil.isNotBlank(reqDTO.getName()), RechargeSku::getName, reqDTO.getName())
                .like(StrUtil.isNotBlank(reqDTO.getSkuCode()), RechargeSku::getSkuCode, reqDTO.getSkuCode())
                .eq(reqDTO.getSkuType() != null, RechargeSku::getSkuType, reqDTO.getSkuType())
                .eq(reqDTO.getStatus() != null, RechargeSku::getStatus, reqDTO.getStatus());

        if (!StringUtils.hasText(reqDTO.getSortField())) {
            queryWrapper.orderByAsc(RechargeSku::getSort);
        }

        Page<RechargeSku> page = this.page(reqDTO.toPage(), queryWrapper);
        return PageResult.of(page, this::convertToRespDTO);
    }

    @Override
    public AdminSkuPageRespDTO querySkuDetail(Long id) {
        RechargeSku sku = this.getById(id);
        if (sku == null) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "商品套餐不存在");
        }
        return convertToRespDTO(sku);
    }

    private AdminSkuPageRespDTO convertToRespDTO(RechargeSku sku) {
        AdminSkuPageRespDTO dto = new AdminSkuPageRespDTO();
        BeanUtil.copyProperties(sku, dto);

        if (sku.getOriginalPrice() != null) {
            dto.setOriginalPriceYuan(BigDecimal.valueOf(sku.getOriginalPrice())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
        }
        if (sku.getActualPrice() != null) {
            dto.setActualPriceYuan(BigDecimal.valueOf(sku.getActualPrice())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
        }

        // 类型解析
        if (sku.getSkuType() != null) {
            if (sku.getSkuType().equals(SkuTypeEnum.POINT_PKG.getCode())) {
                dto.setSkuTypeDesc("积分充值包");
            } else if (sku.getSkuType().equals(SkuTypeEnum.VIP_CARD.getCode())) {
                dto.setSkuTypeDesc("VIP会员卡");
            } else {
                dto.setSkuTypeDesc("未知类型(" + sku.getSkuType() + ")");
            }
        }

        // 状态解析
        if (sku.getStatus() != null) {
            dto.setStatusDesc(sku.getStatus().equals(SkuStatusEnum.ON_SALE.getCode()) ? "上架" : "下架");
        }

        return dto;
    }
}
