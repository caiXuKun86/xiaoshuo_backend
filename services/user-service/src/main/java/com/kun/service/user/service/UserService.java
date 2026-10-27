package com.kun.service.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.api.dto.user.UserAssetsUpdateDTO;
import com.kun.service.user.domain.User;
import com.kun.service.user.dto.req.*;
import com.kun.service.user.dto.resp.RefreshTokenRespDTO;
import com.kun.service.user.dto.resp.UserLoginRespDTO;
import com.kun.service.user.dto.resp.UserProfileQueryRespDTO;
import com.kun.service.user.dto.resp.UserRegisterRespDTO;
import com.kun.service.user.mq.message.PayOrderSuccessEvent;

/**
* @author Lenovo
* @description 针对表【user(用户基础信息表)】的数据库操作Service
* @createDate 2026-09-23 09:13:15
*/
public interface UserService extends IService<User> {

    UserRegisterRespDTO register(UserRegisterReqDTO userRegisterReqDTO);

    UserLoginRespDTO login(UserLoginReqDTO userLoginReqDTO);

    RefreshTokenRespDTO refreshToken(String refreshToken);

    void logout();

    void changePassword(ChangePasswordReqDTO changePasswordReqDTO);

    UserProfileQueryRespDTO queryUserProfile();

    void updateUserProfile(UserProfileUpdateReqDTO userProfileUpdateReqDTO);

    void updatePoints(UserAssetsUpdateDTO updateDTO);

    void updateUserAssetOnOrderPaySuccess(PayOrderSuccessEvent event);

    /**
     * 当前登录端申请跨端单点登录一次性 Ticket
     */
    String createSsoTicket();

    /**
     * 目标端使用 Ticket 换取目标端专属的 Token (实现完全独立的会话隔离)
     */
    UserLoginRespDTO exchangeSsoTicket(SsoExchangeReqDTO reqDTO);
}
