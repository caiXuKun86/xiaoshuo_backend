package com.kun.service.comment.service.user.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.api.client.BookFeignClient;
import com.kun.api.dto.book.BookDTO;
import com.kun.common.core.constant.RocketMQConstants;
import com.kun.common.core.context.UserContextHolder;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.redis.constant.RedisKeyConstants;
import com.kun.service.comment.domain.BookRating;
import com.kun.service.comment.dto.user.req.BookRatingReqDTO;
import com.kun.service.comment.dto.user.resp.BookRatingDetailRespDTO;
import com.kun.service.comment.dto.user.resp.BookRatingRespDTO;
import com.kun.service.comment.mapper.BookRatingMapper;
import com.kun.service.comment.mq.event.BookRatingEvent;
import com.kun.service.comment.service.user.BookRatingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.common.message.Message;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * @author Lenovo
 * @description 针对表【book_rating(书籍评分表)】的数据库操作Service实现
 * @createDate 2026-10-02 19:42:59
 */
@RequiredArgsConstructor
@Service
@Slf4j
public class BookRatingServiceImpl extends ServiceImpl<BookRatingMapper, BookRating> implements BookRatingService {

    private final DefaultMQProducer defaultMQProducer;
    private final BookFeignClient bookFeignClient;
    private final RedissonClient redissonClient;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BookRatingRespDTO bookRating(BookRatingReqDTO bookRatingReqDTO) {
        Long userId = UserContextHolder.getUserId();
        Long bookId = bookRatingReqDTO.getBookId();
        Integer score = bookRatingReqDTO.getScore();
        if (score < 1 || score > 5) {
            throw new BusinessException(ResultCode.RATING_SCORE_ILLEGAL);
        }
        BookDTO bookDTO = bookFeignClient.getBookById(bookId).checkAndGetData();
        RLock lock = redissonClient.getLock(String.format(RedisKeyConstants.LOCK_COMMENT_RATING, userId, bookId));
        boolean b = lock.tryLock();
        if (!b) {
            throw new BusinessException(ResultCode.REQUEST_RATE_LIMIT);
        }
        BigDecimal latestScore;
        try {
            Long count = this.lambdaQuery()
                    .eq(BookRating::getUserId, userId)
                    .eq(BookRating::getBookId, bookId)
                    .count();
            if (count > 0) {
                throw new BusinessException(ResultCode.ALREADY_RATED);
            }
            BookRating newRating = new BookRating();
            newRating.setUserId(userId);
            newRating.setBookId(bookId);
            newRating.setScore(score);
            newRating.setUserId(userId);
            this.save(newRating);

            BookRatingEvent event = new BookRatingEvent(bookId, userId, score, System.currentTimeMillis());
            String bizKey = "rating_" + userId + "_" + bookId + "_" + System.currentTimeMillis();
            Message message = new Message(
                    RocketMQConstants.COMMENT_TOPIC,
                    RocketMQConstants.COMMENT_BOOK_RATING_UPDATE_TAG,
                    bizKey,
                    JSONUtil.toJsonStr(event).getBytes()
            );
            // 3. 改为同步发送，超时设为 2000ms（或者捕获异常回滚）
            try {
                SendResult sendResult = defaultMQProducer.send(message, RocketMQConstants.DEFAULT_SEND_TIMEOUT_MS);
                if (sendResult.getSendStatus() != SendStatus.SEND_OK) {
                    log.error("RocketMQ 发送状态异常: {}", sendResult.getSendStatus());
                    throw new BusinessException(ResultCode.UNAVAILABLE_SERVICE, "评分服务繁忙，请稍后重试");
                }
            } catch (Exception e) {
                log.error("MQ 消息发送失败，触发打分事务回滚, error: {}", e.getMessage());
                // 关键点：抛出业务异常，让数据库的 this.save(newRating) 自动回滚！
                throw new BusinessException(ResultCode.UNAVAILABLE_SERVICE, "评分服务繁忙，请稍后重试");
            }
            int ratingCount = bookDTO.getRatingCount() != null ? bookDTO.getRatingCount() : 0;
            int totalScore = bookDTO.getTotalScore() != null ? bookDTO.getTotalScore() : 0;
            latestScore = BigDecimal.valueOf(totalScore + score)
                    .divide(BigDecimal.valueOf(ratingCount + 1), 1, RoundingMode.HALF_UP);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }


        // 6. 构造并返回结果
        return BookRatingRespDTO.builder()
                .bookId(bookId)
                .userScore(score)
                .bookLatestScore(latestScore)
                .build();
    }

    @Override
    public BookRatingDetailRespDTO queryBookRatingDetail(Long bookId) {
        BookDTO bookDTO = bookFeignClient.getBookById(bookId).checkAndGetData();
        Long userId = UserContextHolder.getUserId();

        BookRatingDetailRespDTO respDTO = this.baseMapper.selectBookRatingDetail(bookId, userId);
        if (respDTO == null) {
            respDTO = BookRatingDetailRespDTO.builder()
                    .bookId(bookId)
                    .ratingCount(0)
                    .oneStarPercent(BigDecimal.ZERO)
                    .twoStarPercent(BigDecimal.ZERO)
                    .threeStarPercent(BigDecimal.ZERO)
                    .fourStarPercent(BigDecimal.ZERO)
                    .fiveStarPercent(BigDecimal.ZERO)
                    .hasRated(false)
                    .userScore(null)
                    .build();
        }

        int totalCount = respDTO.getRatingCount() != null ? respDTO.getRatingCount() : 0;
        int bookRatingCount = bookDTO.getRatingCount() != null ? bookDTO.getRatingCount() : 0;
        respDTO.setRatingCount(Math.max(totalCount, bookRatingCount));

        BigDecimal bookScore = bookDTO.getScore();
        if (totalCount == 0) {
            respDTO.setScore(bookScore != null ? bookScore : BigDecimal.ZERO);
        } else if (bookScore != null && bookScore.compareTo(BigDecimal.ZERO) != 0) {
            respDTO.setScore(bookScore);
        } else if (respDTO.getScore() == null) {
            respDTO.setScore(BigDecimal.ZERO);
        }

        return respDTO;
    }
}




