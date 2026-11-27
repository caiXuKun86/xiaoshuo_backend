package com.kun.service.user.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.api.dto.user.UserAssetsUpdateDTO;
import com.kun.common.core.constant.SecurityConstants;
import com.kun.common.core.context.LoginUser;
import com.kun.common.core.context.UserContextHolder;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.enums.UserGenderEnum;
import com.kun.common.core.enums.UserVipLevelEnum;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.core.utils.JwtUtils;
import com.kun.common.oss.constants.OSSConstants;
import com.kun.common.redis.constant.RedisKeyConstants;
import com.kun.service.user.domain.User;
import com.kun.service.user.domain.UserAssetLog;
import com.kun.service.user.dto.req.*;
import com.kun.service.user.dto.resp.RefreshTokenRespDTO;
import com.kun.service.user.dto.resp.UserLoginRespDTO;
import com.kun.service.user.dto.resp.UserProfileQueryRespDTO;
import com.kun.service.user.dto.resp.UserRegisterRespDTO;
import com.kun.service.user.mapper.UserAssetLogMapper;
import com.kun.service.user.mapper.UserMapper;
import com.kun.service.user.service.UserService;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * @author Lenovo
 * @description 针对表【user(用户基础信息表)】的数据库操作Service实现
 * @createDate 2026-09-23 09:13:15
 */
@RequiredArgsConstructor
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final StringRedisTemplate stringRedisTemplate;
    private final UserAssetLogMapper userAssetLogMapper;

    @Override
    public UserRegisterRespDTO register(UserRegisterReqDTO userRegisterReqDTO) {
        String username = userRegisterReqDTO.getUsername();
        String password = userRegisterReqDTO.getPassword();
        String confirmPassword = userRegisterReqDTO.getConfirmPassword();
        String nickName = userRegisterReqDTO.getNickName();

        if (StrUtil.hasBlank(username, password, confirmPassword)) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "用户名和密码不能为空");
        }

        if (!username.matches("^[a-zA-Z0-9]{6,20}$")) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "用户名必须6~20位,且不包含特殊字符");
        }
        if (password.length() < 6 || password.length() > 20) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "密码必须6~20位");
        }
        if (StrUtil.isNotBlank(nickName) && (nickName.length() < 4 || nickName.length() > 20)) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "昵称必须4~20位");
        }
        if (!ObjUtil.equals(password, confirmPassword)) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "密码与确认密码不一致");
        }

        Long count = this.lambdaQuery().eq(User::getUsername, username).count();
        if (count > 0) {
            throw new BusinessException(ResultCode.USER_ALREADY_EXISTS);
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(BCrypt.hashpw(password));
        Integer gender = userRegisterReqDTO.getGender();
        user.setGender(gender != null && UserGenderEnum.getByCode(gender) != null ? gender : UserGenderEnum.UNKNOWN.getCode());
        user.setNickName(StrUtil.isNotBlank(nickName) ? nickName : String.format("书友_%s", RandomUtil.randomNumbers(6)));
        user.setAvatar(OSSConstants.DEFAULT_AVATAR_URL);
        user.setRole("user");

        boolean save = this.save(user);
        if (!save) {
            throw new BusinessException(ResultCode.USER_ALREADY_EXISTS);
        }

        return new UserRegisterRespDTO(user.getId(), user.getUsername(), user.getNickName());
    }

    @Override
    public UserLoginRespDTO login(UserLoginReqDTO userLoginReqDTO) {
        String username = userLoginReqDTO.getUsername();
        String password = userLoginReqDTO.getPassword();
        if (StrUtil.hasBlank(username, password)) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "用户名和密码不能为空");
        }
        if (!username.matches("^[a-zA-Z0-9]{6,20}$")) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "用户名必须6~20位,且不包含特殊字符");
        }
        if (password.length() < 6 || password.length() > 20) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "密码必须6~20位");
        }

        User user = this.lambdaQuery().eq(User::getUsername, username).one();
        if (user == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "用户不存在");
        }

        boolean isMatch = BCrypt.checkpw(password, user.getPassword());
        if (!isMatch) {
            throw new BusinessException(ResultCode.PASSWORD_ERROR);
        }

        // 识别客户端类型 (默认 user_web，支持 writer_web, admin_web, app 等多端隔离)
        String clientType = StrUtil.blankToDefault(userLoginReqDTO.getClientType(), SecurityConstants.DEFAULT_CLIENT_TYPE);
        Long userId = user.getId();

        LoginUser loginUser = LoginUser.builder()
                .userId(userId)
                .userName(user.getUsername())
                .role(user.getRole())
                .clientType(clientType)
                .build();
        String accessToken = JwtUtils.generateAccessToken(loginUser);
        String refreshToken = JwtUtils.generateRefreshToken(userId, clientType);

        // 多端隔离存储 Token：同端互踢，不同端独立共存
        String accessTokenRedisKey = RedisKeyConstants.buildUserTokenKey(clientType, userId);
        String refreshTokenRedisKey = RedisKeyConstants.buildUserRefreshTokenKey(clientType, userId);
        stringRedisTemplate.opsForValue().set(
                accessTokenRedisKey,
                accessToken,
                2,
                TimeUnit.HOURS
        );
        stringRedisTemplate.opsForValue().set(
                refreshTokenRedisKey,
                refreshToken,
                14,
                TimeUnit.DAYS
        );

        UserLoginRespDTO userLoginRespDTO = new UserLoginRespDTO();
        userLoginRespDTO.setUserId(userId);
        userLoginRespDTO.setUserName(user.getUsername());
        userLoginRespDTO.setNickName(user.getNickName());
        userLoginRespDTO.setAccessToken(accessToken);
        userLoginRespDTO.setRefreshToken(refreshToken);
        userLoginRespDTO.setExpiresIn(7200L);
        userLoginRespDTO.setIsWriter(user.getIsWriter());
        userLoginRespDTO.setRole(user.getRole());
        userLoginRespDTO.setClientType(clientType);
        return userLoginRespDTO;
    }

    @Override
    public RefreshTokenRespDTO refreshToken(String refreshToken) {
        Claims claims;
        try {
            claims = JwtUtils.parseToken(refreshToken);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.REFRESH_TOKEN_EXPIRED);
        }

        Long userId = Long.valueOf(claims.getSubject());
        String clientType = claims.get("clientType", String.class);
        if (StrUtil.isBlank(clientType)) {
            clientType = SecurityConstants.DEFAULT_CLIENT_TYPE;
        }

        String accessTokenRedisKey = RedisKeyConstants.buildUserTokenKey(clientType, userId);
        String refreshTokenRedisKey = RedisKeyConstants.buildUserRefreshTokenKey(clientType, userId);

        String cachedRefreshToken = stringRedisTemplate.opsForValue().get(refreshTokenRedisKey);


        // 校验 Redis 中的 RefreshToken 是否匹配（防伪造、防已被注销）
        if (cachedRefreshToken == null || !cachedRefreshToken.equals(refreshToken)) {
            throw new BusinessException(ResultCode.REFRESH_TOKEN_EXPIRED);
        }
        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "用户不存在");
        }

        // 签发对应端新的 AccessToken 和 RefreshToken（滑动刷新）
        LoginUser loginUser = LoginUser.builder()
                .userId(userId)
                .userName(user.getUsername())
                .role(user.getRole())
                .clientType(clientType)
                .build();
        String newAccessToken = JwtUtils.generateAccessToken(loginUser);
        String newRefreshToken = JwtUtils.generateRefreshToken(userId, clientType);

        // 更新 Redis 中的凭证
        stringRedisTemplate.opsForValue().set(
                accessTokenRedisKey,
                newAccessToken,
                24,
                TimeUnit.HOURS
        );
        stringRedisTemplate.opsForValue().set(
                refreshTokenRedisKey,
                newRefreshToken,
                14,
                TimeUnit.DAYS
        );
        return new RefreshTokenRespDTO(newAccessToken, newRefreshToken, 86400L);
    }

    @Override
    public void logout() {
        Long userId = UserContextHolder.getUserId();
        if (userId == null) {
            return;
        }
        LoginUser loginUser = UserContextHolder.get();
        String clientType = (loginUser != null && StrUtil.isNotBlank(loginUser.getClientType()))
                ? loginUser.getClientType()
                : SecurityConstants.DEFAULT_CLIENT_TYPE;

        stringRedisTemplate.delete(RedisKeyConstants.buildUserTokenKey(clientType, userId));
        stringRedisTemplate.delete(RedisKeyConstants.buildUserRefreshTokenKey(clientType, userId));

    }

    @Override
    public void changePassword(ChangePasswordReqDTO changePasswordReqDTO) {
        Long userId = UserContextHolder.getUserId();

        String oldPassword = changePasswordReqDTO.getOldPassword();
        String newPassword = changePasswordReqDTO.getNewPassword();
        String confirmPassword = changePasswordReqDTO.getConfirmPassword();

        if (StrUtil.hasBlank(oldPassword, newPassword, confirmPassword)) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "密码不能为空");
        }
        if (newPassword.length() < 8 || newPassword.length() > 20) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "密码必须8~20位");
        }

        if (!ObjUtil.equals(newPassword, confirmPassword)) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "密码与确认密码不一致");
        }

        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "用户不存在");
        }

        boolean isMatch = BCrypt.checkpw(oldPassword, user.getPassword());
        if (!isMatch) {
            throw new BusinessException(ResultCode.PASSWORD_ERROR, "原密码输入不正确");
        }

        boolean update = this.lambdaUpdate()
                .set(User::getPassword, BCrypt.hashpw(newPassword))
                .eq(User::getId, userId)
                .update();
        if (!update) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "修改失败");
        }

        // 修改密码属于高危安全操作，强制清理全端 Token 会话凭据，要求所有设备重新登录
        clearAllUserTokens(userId);
    }

    /**
     * 清理指定用户在全端的 Token 会话凭证 (用于密码修改、账号封禁等场景)
     */
    private void clearAllUserTokens(Long userId) {
        if (userId == null) {
            return;
        }
        // 清理各端 AccessToken
        Set<String> tokenKeys = stringRedisTemplate.keys(String.format(RedisKeyConstants.USER_ALL_TOKEN_PATTERN, userId));
        if (tokenKeys != null && !tokenKeys.isEmpty()) {
            stringRedisTemplate.delete(tokenKeys);
        }
        // 清理各端 RefreshToken
        Set<String> refreshKeys = stringRedisTemplate.keys(String.format(RedisKeyConstants.USER_ALL_REFRESH_TOKEN_PATTERN, userId));
        if (refreshKeys != null && !refreshKeys.isEmpty()) {
            stringRedisTemplate.delete(refreshKeys);
        }

    }

    @Override
    public UserProfileQueryRespDTO queryUserProfile() {
        Long userId = UserContextHolder.getUserId();
        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "用户不存在");
        }
        UserProfileQueryRespDTO userProfileQueryRespDTO = new UserProfileQueryRespDTO();
        BeanUtil.copyProperties(user, userProfileQueryRespDTO);
        Integer isVip = user.getIsVip();
        userProfileQueryRespDTO.setVipDaysRemaining(isVip == 0 ? 0 : (int) ChronoUnit.DAYS.between(LocalDateTime.now(), user.getVipExpireTime()));

        return userProfileQueryRespDTO;
    }

    @Override
    public void updateUserProfile(UserProfileUpdateReqDTO userProfileUpdateReqDTO) {

        Long userId = UserContextHolder.getUserId();

        String nickName = userProfileUpdateReqDTO.getNickname();
        String avatar = userProfileUpdateReqDTO.getAvatar();
        Integer gender = userProfileUpdateReqDTO.getGender();

        if (nickName.length() < 4 || nickName.length() > 20) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "昵称必须4~20位");
        }
        if (gender != null && UserGenderEnum.getByCode(gender) == null) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "性别不存在");
        }
        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "用户不存在");
        }

        boolean update = this.lambdaUpdate()
                .set(StrUtil.isNotBlank(nickName), User::getNickName, nickName)
                .set(StrUtil.isNotBlank(avatar), User::getAvatar, avatar)
                .set(gender != null, User::getGender, gender)
                .eq(User::getId, userId)
                .update();
        if (!update) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "修改信息失败");
        }

    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer updateUserAssets(UserAssetsUpdateDTO updateDTO) {
        Long userId = updateDTO.getUserId();
        // 1. 防御 null 值为 0
        int balanceChange = updateDTO.getBalanceChange() != null ? updateDTO.getBalanceChange() : 0;
        Integer vipDays = updateDTO.getVipDays();
        String orderNo = updateDTO.getOrderNo();

        // 2. 幂等前置校验 (针对带订单号的充值场景)
        if (StrUtil.isNotBlank(orderNo)) {
            Long count = userAssetLogMapper.selectCount(
                    new LambdaQueryWrapper<UserAssetLog>()
                            .eq(UserAssetLog::getOrderNo, orderNo)
            );
            if (count > 0) {
                return null;
            }
        }

        // 3. 行级悲观锁锁定用户
        User user = baseMapper.selectByUserIdForUpdate(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        int balanceBefore = user.getPointBalance() != null ? user.getPointBalance() : 0;
        int balanceAfter = balanceBefore + balanceChange;

        // 4. 【关键】：扣减积分时（章节兑换）严防扣成负数！
        if (balanceAfter < 0) {
            throw new BusinessException(ResultCode.INSUFFICIENT_BALANCE);
        }

        // 5. 动态构建更新语句（有 VIP 才更 VIP，有积分变动才更积分）
        LambdaUpdateWrapper<User> updateWrapper = new LambdaUpdateWrapper<User>().eq(User::getId, userId);

        if (balanceChange != 0) {
            updateWrapper.set(User::getPointBalance, balanceAfter);
        }

        if (vipDays != null && vipDays > 0) {
            LocalDateTime vipExpireTime = user.getVipExpireTime();
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime trueVipExpireTime = (vipExpireTime == null || vipExpireTime.isBefore(now)) ? now : vipExpireTime;

            updateWrapper.set(User::getIsVip, UserVipLevelEnum.VIP.getCode())
                    .set(User::getVipExpireTime, trueVipExpireTime.plusDays(vipDays));
        }

        this.update(updateWrapper);

        // 6. 记录资产与交易流水
        UserAssetLog assetLog = new UserAssetLog();
        assetLog.setUserId(userId);
        assetLog.setChangeType(updateDTO.getChangeType());
        assetLog.setBalanceChange(balanceChange);
        assetLog.setBalanceBefore(balanceBefore);
        assetLog.setBalanceAfter(balanceAfter);
        assetLog.setBizId(updateDTO.getBizId());
        assetLog.setOrderNo(orderNo);
        assetLog.setTitle(updateDTO.getTitle());

        userAssetLogMapper.insert(assetLog);
        return balanceAfter;
    }



    @Override
    public String createSsoTicket() {
        Long userId = UserContextHolder.getUserId();
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        String ticket = "sso-" + IdUtil.fastSimpleUUID();
        String redisKey = RedisKeyConstants.SSO_TICKET_PREFIX + ticket;
        stringRedisTemplate.opsForValue().set(redisKey, String.valueOf(userId), 60, TimeUnit.SECONDS);
        return ticket;
    }

    @Override
    public UserLoginRespDTO exchangeSsoTicket(SsoExchangeReqDTO reqDTO) {
        String ticket = reqDTO.getTicket();
        if (StrUtil.isBlank(ticket)) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "Ticket 不能为空");
        }
        String targetClientType = StrUtil.blankToDefault(reqDTO.getTargetClientType(), SecurityConstants.WRITER_CLIENT_TYPE);

        String redisKey = RedisKeyConstants.SSO_TICKET_PREFIX + ticket;
        // 一次性获取并销毁，杜绝重放攻击
        String userIdStr = stringRedisTemplate.opsForValue().getAndDelete(redisKey);
        if (StrUtil.isBlank(userIdStr)) {
            throw new BusinessException(ResultCode.TOKEN_INVALID, "单点登录凭证已过期或已失效，请重新登录");
        }

        Long userId = Long.valueOf(userIdStr);
        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "用户不存在");
        }

        // 为目标端生成全新专属 Token (Claims 携带目标端 clientType，如 writer_web)
        LoginUser loginUser = LoginUser.builder()
                .userId(userId)
                .userName(user.getUsername())
                .role(user.getRole())
                .clientType(targetClientType)
                .build();
        String accessToken = JwtUtils.generateAccessToken(loginUser);
        String refreshToken = JwtUtils.generateRefreshToken(userId, targetClientType);

        // 存入目标端独立 Redis Key (如 user:token:writer_web:{userId})
        String accessTokenRedisKey = RedisKeyConstants.buildUserTokenKey(targetClientType, userId);
        String refreshTokenRedisKey = RedisKeyConstants.buildUserRefreshTokenKey(targetClientType, userId);
        stringRedisTemplate.opsForValue().set(
                accessTokenRedisKey,
                accessToken,
                24,
                TimeUnit.HOURS
        );
        stringRedisTemplate.opsForValue().set(
                refreshTokenRedisKey,
                refreshToken,
                14,
                TimeUnit.DAYS
        );

        UserLoginRespDTO respDTO = new UserLoginRespDTO();
        respDTO.setUserId(userId);
        respDTO.setUserName(user.getUsername());
        respDTO.setNickName(user.getNickName());
        respDTO.setAccessToken(accessToken);
        respDTO.setRefreshToken(refreshToken);
        respDTO.setExpiresIn(86400L);
        respDTO.setIsWriter(user.getIsWriter());
        respDTO.setRole(user.getRole());
        respDTO.setClientType(targetClientType);
        return respDTO;
    }

}
