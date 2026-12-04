package com.kun.service.pay.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.common.core.enums.SkuStatusEnum;
import com.kun.common.core.enums.SkuTypeEnum;
import com.kun.service.pay.domain.RechargeSku;
import com.kun.service.pay.dto.user.resp.SkuListQueryRespDTO;
import com.kun.service.pay.mapper.RechargeSkuMapper;
import com.kun.service.pay.service.RechargeSkuService;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author Lenovo
 * @description 针对表【recharge_sku(充值套餐与商品SKU配置表)】的数据库操作Service实现
 * @createDate 2026-10-09 08:48:04
 */
@Service
public class RechargeSkuServiceImpl extends ServiceImpl<RechargeSkuMapper, RechargeSku> implements RechargeSkuService {

    @Override
    public SkuListQueryRespDTO querySkuList() {
        List<RechargeSku> list = this.lambdaQuery()
                .eq(RechargeSku::getStatus, SkuStatusEnum.ON_SALE.getCode())
                .orderByAsc(RechargeSku::getSort)
                .list();
        Map<Integer, List<RechargeSku>> collect = list.stream()
                .collect(Collectors.groupingBy(
                        RechargeSku::getSkuType,
                        LinkedHashMap::new,       // 指定使用 LinkedHashMap 保留遇到顺序
                        Collectors.toList()
                ));
        SkuListQueryRespDTO dto = new SkuListQueryRespDTO();
        List<RechargeSku> pointSkus = collect.get(SkuTypeEnum.POINT_PKG.getCode());
        if (pointSkus != null) {
            dto.setPointPackages(pointSkus.stream().map(pointSku -> {
                SkuListQueryRespDTO.PointDTO pointDTO = BeanUtil.copyProperties(pointSku, SkuListQueryRespDTO.PointDTO.class);
                pointDTO.setId(pointSku.getId());
                pointDTO.setSkuId(pointSku.getId());
                return pointDTO;
            }).toList());
        } else {
            dto.setPointPackages(List.of());
        }

        List<RechargeSku> vipSkus = collect.get(SkuTypeEnum.VIP_CARD.getCode());
        if (vipSkus != null) {
            dto.setVipPackages(vipSkus.stream().map(vipSku -> {
                SkuListQueryRespDTO.VipDTO vipDTO = BeanUtil.copyProperties(vipSku, SkuListQueryRespDTO.VipDTO.class);
                vipDTO.setId(vipSku.getId());
                vipDTO.setSkuId(vipSku.getId());
                return vipDTO;
            }).toList());
        } else {
            dto.setVipPackages(List.of());
        }
        return dto;

    }
}




