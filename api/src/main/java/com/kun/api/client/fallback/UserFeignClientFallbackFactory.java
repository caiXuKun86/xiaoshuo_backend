package com.kun.api.client.fallback;

import com.kun.api.client.UserFeignClient;
import com.kun.api.dto.user.RegisterWriterDTO;
import com.kun.api.dto.user.UserAssetsUpdateDTO;
import com.kun.api.dto.user.UserDTO;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.core.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

@Slf4j
@Component
public class UserFeignClientFallbackFactory implements FallbackFactory<UserFeignClient> {

    @Override
    public UserFeignClient create(Throwable cause) {
        return new UserFeignClient() {
            @Override
            public Result<UserDTO> getUserById(Long userId) {
                log.error("调用 service-user 失败，触发降级，原因: {}", cause.getMessage());
                // 返回兜底的默认值或友好提示
                return Result.fail(503, "用户服务不可用(降级响应)");
            }

            @Override
            public Result<List<UserDTO>> getUserByIds(Collection<Long> userIds) {
                log.error("调用 service-user 失败，触发降级，原因: {}", cause.getMessage());
                return Result.fail(503, "用户服务不可用(降级响应)");
            }

            @Override
            public Result<Boolean> updateUserAsset(UserAssetsUpdateDTO updateDTO) {
                throw new BusinessException(ResultCode.UNAVAILABLE_SERVICE, "资产更新服务异常，操作已取消: " + cause.getMessage());
            }


            @Override
            public Result<Boolean> registerWriter(RegisterWriterDTO registerWriterDTO) {
                throw new BusinessException(ResultCode.UNAVAILABLE_SERVICE, "作家入驻服务暂不可用: " + cause.getMessage());
            }
        };
    }
}