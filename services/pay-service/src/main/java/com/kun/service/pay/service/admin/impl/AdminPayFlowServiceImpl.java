package com.kun.service.pay.service.admin.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.common.core.enums.PayChannelEnum;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.database.page.PageResult;
import com.kun.service.pay.domain.PayFlow;
import com.kun.service.pay.dto.admin.req.AdminPayFlowPageReqDTO;
import com.kun.service.pay.dto.admin.resp.AdminPayFlowPageRespDTO;
import com.kun.service.pay.mapper.PayFlowMapper;
import com.kun.service.pay.service.admin.AdminPayFlowService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
public class AdminPayFlowServiceImpl extends ServiceImpl<PayFlowMapper, PayFlow> implements AdminPayFlowService {

    @Override
    public PageResult<AdminPayFlowPageRespDTO> queryFlowPage(AdminPayFlowPageReqDTO reqDTO) {
        LambdaQueryWrapper<PayFlow> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper
                .like(StrUtil.isNotBlank(reqDTO.getFlowNo()), PayFlow::getFlowNo, reqDTO.getFlowNo())
                .like(StrUtil.isNotBlank(reqDTO.getOrderNo()), PayFlow::getOrderNo, reqDTO.getOrderNo())
                .like(StrUtil.isNotBlank(reqDTO.getChannelTradeNo()), PayFlow::getChannelTradeNo, reqDTO.getChannelTradeNo())
                .eq(reqDTO.getUserId() != null, PayFlow::getUserId, reqDTO.getUserId())
                .eq(reqDTO.getPayChannel() != null, PayFlow::getPayChannel, reqDTO.getPayChannel())
                .eq(reqDTO.getFlowStatus() != null, PayFlow::getFlowStatus, reqDTO.getFlowStatus())
                .ge(reqDTO.getStartTime() != null, PayFlow::getCreateTime, reqDTO.getStartTime())
                .le(reqDTO.getEndTime() != null, PayFlow::getCreateTime, reqDTO.getEndTime());

        if (!StringUtils.hasText(reqDTO.getSortField())) {
            queryWrapper.orderByDesc(PayFlow::getCreateTime);
        }

        Page<PayFlow> page = this.page(reqDTO.toPage(), queryWrapper);
        return PageResult.of(page, this::convertToRespDTO);
    }

    @Override
    public AdminPayFlowPageRespDTO queryFlowDetail(Long id) {
        PayFlow payFlow = this.getById(id);
        if (payFlow == null) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "流水记录不存在");
        }
        return convertToRespDTO(payFlow);
    }

    private AdminPayFlowPageRespDTO convertToRespDTO(PayFlow payFlow) {
        AdminPayFlowPageRespDTO dto = new AdminPayFlowPageRespDTO();
        BeanUtil.copyProperties(payFlow, dto);

        if (payFlow.getPayAmount() != null) {
            dto.setPayAmountYuan(BigDecimal.valueOf(payFlow.getPayAmount())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
        }

        dto.setPayChannelDesc(formatPayChannel(payFlow.getPayChannel()));
        dto.setFlowStatusDesc(formatFlowStatus(payFlow.getFlowStatus()));

        return dto;
    }

    private String formatPayChannel(Integer payChannel) {
        if (payChannel == null) {
            return "未指定";
        }
        PayChannelEnum channelEnum = PayChannelEnum.getByCode(payChannel);
        if (channelEnum != null) {
            return channelEnum.getDescription();
        }
        return switch (payChannel) {
            case 1 -> "微信支付";
            case 2 -> "支付宝";
            case 3 -> "苹果IAP";
            default -> "渠道(" + payChannel + ")";
        };
    }

    private String formatFlowStatus(Integer flowStatus) {
        if (flowStatus == null) {
            return "未知状态";
        }
        return switch (flowStatus) {
            case 0 -> "发起中";
            case 1 -> "支付成功";
            case 2 -> "支付失败";
            case 3 -> "已退款";
            default -> "状态(" + flowStatus + ")";
        };
    }
}
