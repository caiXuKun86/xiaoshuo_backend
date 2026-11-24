package com.kun.service.user.task;

import cn.hutool.core.collection.CollUtil;
import com.kun.common.core.enums.UserVipLevelEnum;
import com.kun.common.redis.constant.RedisKeyConstants;
import com.kun.service.user.domain.User;
import com.kun.service.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserTask {

    private final UserService userService;
    private final TransactionTemplate transactionTemplate;
    private final RedissonClient redissonClient;

    /**
     * 每 60 分钟扫描并更新一次过期 VIP 用户的状态
     */
    @Scheduled(cron = "0 0 0/1 * * ?")
    public void updateUserVipStatus() {
        String redisKey = RedisKeyConstants.UPDATE_VIP_STATUS;
        RLock lock = redissonClient.getLock(redisKey);

        // 1. 等待 0 秒，获得锁后最多持有 30 分钟，防止任务异常 hang 死导致锁永久不释放
        boolean acquired = false;
        try {
            acquired = lock.tryLock(0, 30, TimeUnit.MINUTES);
            if (!acquired) {
                log.info("[VIP过期任务] 当前任务正在其他实例执行中，跳过本次调度");
                return;
            }

            // 2. 固定统一的时间基准点，避免循环内时间漂移
            LocalDateTime now = LocalDateTime.now();
            long lastId = 0L;
            int totalProcessed = 0;

            while (true) {
                // 3. 【核心修复】：必须显式加上 orderByAsc(User::getId)，保证游标顺序递增
                List<User> expiredList = userService.lambdaQuery()
                        .select(User::getId, User::getVipExpireTime)
                        .eq(User::getIsVip, UserVipLevelEnum.VIP.getCode())
                        .le(User::getVipExpireTime, now)
                        .gt(User::getId, lastId)
                        .orderByAsc(User::getId)
                        .last("LIMIT 500")
                        .list();

                if (CollUtil.isEmpty(expiredList)) {
                    break;
                }

                List<Long> userIds = expiredList.stream().map(User::getId).toList();

                try {
                    // 4. 小事务处理本批次更新
                    transactionTemplate.executeWithoutResult(status -> {
                        // 【核心修复】：UPDATE 必须附带 vipExpireTime <= now，防止强制覆盖刚刚续费的用户！
                        boolean update = userService.lambdaUpdate()
                                .set(User::getIsVip, UserVipLevelEnum.NORMAL.getCode())
                                .eq(User::getIsVip, UserVipLevelEnum.VIP.getCode())
                                .le(User::getVipExpireTime, now)
                                .in(User::getId, userIds)
                                .update();

                        if (update) {
                            log.info("[VIP过期任务] 成功处理 {} 个用户的 VIP 过期降级", userIds.size());
                        }
                    });

                    // 5. 【核心修复】：更新成功后才安全推进 lastId 游标
                    lastId = expiredList.get(expiredList.size() - 1).getId();
                    totalProcessed += expiredList.size();


                } catch (Exception e) {
                    log.error("[VIP过期任务] 批次处理异常，暂停推进游标，终止本轮重试，lastId: {}", lastId, e);
                    // 批次失败跳出，保留原游标，避免吞异常与数据漏更，等下个周期重试
                    break;
                }
            }
            log.info("[VIP过期任务] 本轮扫描完成，共处理 {} 条过期用户记录", totalProcessed);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("[VIP过期任务] 获取锁被中断", e);
        } finally {
            if (acquired && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}