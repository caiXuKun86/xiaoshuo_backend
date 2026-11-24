package com.kun.service.user.controller;

import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.user.dto.req.AssetLogsPageReqDTO;
import com.kun.service.user.dto.resp.AssetLogPageRespDTO;
import com.kun.service.user.dto.resp.CheckinStatusRespDTO;
import com.kun.service.user.dto.resp.UserCheckinRespDTO;
import com.kun.service.user.dto.resp.UserWalletQueryDTO;
import com.kun.service.user.service.UserAssetLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/user/asset")
@RequiredArgsConstructor
public class UserAssetLogController {

    private final UserAssetLogService userAssetLogService;

    @PostMapping("/checkin")
    public Result<UserCheckinRespDTO> userCheckin() {
        UserCheckinRespDTO userCheckinRespDTO = userAssetLogService.userCheckin();
        return Result.success(userCheckinRespDTO);
    }

    @GetMapping("/checkin/status")
    public Result<CheckinStatusRespDTO> queryCheckinStatus() {
        CheckinStatusRespDTO checkinStatusRespDTO = userAssetLogService.queryCheckinStatus();
        return Result.success(checkinStatusRespDTO);
    }

    @GetMapping("/wallet")
    public Result<UserWalletQueryDTO> queryUserWallet() {
        UserWalletQueryDTO userWalletQueryDTO = userAssetLogService.queryUserWallet();
        return Result.success(userWalletQueryDTO);
    }

    @GetMapping("/logs")
    public Result<PageResult<AssetLogPageRespDTO>> pageAssetLogs(AssetLogsPageReqDTO assetLogsPageReqDTO){
        PageResult<AssetLogPageRespDTO> pageResult = userAssetLogService.pageAssetLogs(assetLogsPageReqDTO);
        return Result.success(pageResult);
    }

}
