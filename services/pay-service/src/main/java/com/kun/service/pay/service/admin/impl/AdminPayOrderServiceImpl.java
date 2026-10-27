package com.kun.service.pay.service.admin.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.common.core.enums.OrderStatusEnum;
import com.kun.common.core.enums.PayChannelEnum;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.enums.SkuTypeEnum;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.database.page.PageResult;
import com.kun.service.pay.domain.PayOrder;
import com.kun.service.pay.dto.admin.req.AdminPayOrderPageReqDTO;
import com.kun.service.pay.dto.admin.resp.AdminPayOrderPageRespDTO;
import com.kun.service.pay.mapper.PayOrderMapper;
import com.kun.service.pay.service.admin.AdminPayOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
public class AdminPayOrderServiceImpl extends ServiceImpl<PayOrderMapper, PayOrder> implements AdminPayOrderService {

    @Override
    public PageResult<AdminPayOrderPageRespDTO> queryOrderPage(AdminPayOrderPageReqDTO reqDTO) {
        LambdaQueryWrapper<PayOrder> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper
                .like(StrUtil.isNotBlank(reqDTO.getOrderNo()), PayOrder::getOrderNo, reqDTO.getOrderNo())
                .eq(reqDTO.getUserId() != null, PayOrder::getUserId, reqDTO.getUserId())
                .eq(reqDTO.getSkuType() != null, PayOrder::getSkuType, reqDTO.getSkuType())
                .eq(reqDTO.getPayChannel() != null, PayOrder::getPayChannel, reqDTO.getPayChannel())
                .eq(reqDTO.getOrderStatus() != null, PayOrder::getOrderStatus, reqDTO.getOrderStatus())
                .ge(reqDTO.getStartTime() != null, PayOrder::getCreateTime, reqDTO.getStartTime())
                .le(reqDTO.getEndTime() != null, PayOrder::getCreateTime, reqDTO.getEndTime());

        if (!StringUtils.hasText(reqDTO.getSortField())) {
            queryWrapper.orderByDesc(PayOrder::getCreateTime);
        }

        Page<PayOrder> page = this.page(reqDTO.toPage(), queryWrapper);
        return PageResult.of(page, this::convertToRespDTO);
    }

    @Override
    public AdminPayOrderPageRespDTO queryOrderDetail(Long id) {
        PayOrder payOrder = this.getById(id);
        if (payOrder == null) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "订单不存在");
        }
        return convertToRespDTO(payOrder);
    }

    private AdminPayOrderPageRespDTO convertToRespDTO(PayOrder payOrder) {
        AdminPayOrderPageRespDTO dto = new AdminPayOrderPageRespDTO();
        BeanUtil.copyProperties(payOrder, dto);

        if (payOrder.getOrderAmount() != null) {
            dto.setOrderAmountYuan(BigDecimal.valueOf(payOrder.getOrderAmount())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
        }
        if (payOrder.getPayAmount() != null) {
            dto.setPayAmountYuan(BigDecimal.valueOf(payOrder.getPayAmount())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
        }

        // 套餐类型描述
        if (payOrder.getSkuType() != null) {
            if (payOrder.getSkuType().equals(SkuTypeEnum.POINT_PKG.getCode())) {
                dto.setSkuTypeDesc("积分充值包");
            } else if (payOrder.getSkuType().equals(SkuTypeEnum.VIP_CARD.getCode())) {
                dto.setSkuTypeDesc("VIP会员卡");
            } else {
                dto.setSkuTypeDesc("未知类型");
            }
        }

        // 支付渠道描述
        dto.setPayChannelDesc(formatPayChannel(payOrder.getPayChannel()));

        // 订单状态描述
        if (payOrder.getOrderStatus() != null) {
            OrderStatusEnum statusEnum = OrderStatusEnum.getByCode(payOrder.getOrderStatus());
            dto.setOrderStatusDesc(statusEnum != null ? statusEnum.getDescription() : "未知状态(" + payOrder.getOrderStatus() + ")");
        }

        return dto;
    }

    private String formatPayChannel(Integer payChannel) {
        if (payChannel == null) {
            return "未选择";
        }
        PayChannelEnum channelEnum = PayChannelEnum.getByCode(payChannel);
        if (channelEnum != null) {
            return channelEnum.getDescription();
        }
        return switch (payChannel) {
            case 0 -> "未选择";
            case 1 -> "微信支付";
            case 2 -> "支付宝";
            case 3 -> "苹果IAP";
            default -> "渠道(" + payChannel + ")";
        };
    }
}
