package com.kun.service.comment.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.api.client.BookFeignClient;
import com.kun.api.dto.book.BookDTO;
import com.kun.common.core.context.UserContextHolder;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.core.result.Result;
import com.kun.common.redis.constant.RedisKeyConstants;
import com.kun.service.comment.domain.BookRating;
import com.kun.service.comment.dto.req.BookRatingReqDTO;
import com.kun.service.comment.dto.resp.BookRatingDetailRespDTO;
import com.kun.service.comment.dto.resp.BookRatingRespDTO;
import com.kun.service.comment.mapper.BookRatingMapper;
import com.kun.service.comment.mq.event.BookRatingUpdateEvent;
import com.kun.service.comment.service.BookRatingService;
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
import java.util.List;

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
        Result<BookDTO> result = bookFeignClient.getBookById(bookId);
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            throw new BusinessException(ResultCode.UNAVAILABLE_SERVICE, "图书查找失败");
        }
        BookDTO bookDTO = result.getData();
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

            BookRatingUpdateEvent event = new BookRatingUpdateEvent(bookId, userId, score, System.currentTimeMillis());
            String bizKey = "rating_" + userId + "_" + bookId + "_" + System.currentTimeMillis();
            Message message = new Message("comment-topic", "tag-bookRating-update", bizKey, JSONUtil.toJsonStr(event).getBytes());
            // 3. 改为同步发送，超时设为 2000ms（或者捕获异常回滚）
            try {
                SendResult sendResult = defaultMQProducer.send(message, 2000);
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
        Result<BookDTO> result = bookFeignClient.getBookById(bookId);
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            throw new BusinessException(ResultCode.UNAVAILABLE_SERVICE, "图书查找失败");
        }
        BookDTO bookDTO = result.getData();

        List<BookRating> ratingList = this.lambdaQuery()
                .eq(BookRating::getBookId, bookId)
                .list();

        BookRatingDetailRespDTO respDTO = new BookRatingDetailRespDTO();
        respDTO.setBookId(bookId);

        int totalCount = ratingList.size();
        int bookRatingCount = bookDTO.getRatingCount() != null ? bookDTO.getRatingCount() : 0;
        respDTO.setRatingCount(Math.max(totalCount, bookRatingCount));

        if (totalCount == 0) {
            respDTO.setScore(bookDTO.getScore() != null ? bookDTO.getScore() : BigDecimal.ZERO);
            respDTO.setOneStarPercent(BigDecimal.ZERO);
            respDTO.setTwoStarPercent(BigDecimal.ZERO);
            respDTO.setThreeStarPercent(BigDecimal.ZERO);
            respDTO.setFourStarPercent(BigDecimal.ZERO);
            respDTO.setFiveStarPercent(BigDecimal.ZERO);
        } else {
            long oneCount = ratingList.stream().filter(r -> r.getScore() != null && r.getScore() == 1).count();
            long twoCount = ratingList.stream().filter(r -> r.getScore() != null && r.getScore() == 2).count();
            long threeCount = ratingList.stream().filter(r -> r.getScore() != null && r.getScore() == 3).count();
            long fourCount = ratingList.stream().filter(r -> r.getScore() != null && r.getScore() == 4).count();

            BigDecimal total = BigDecimal.valueOf(totalCount);
            BigDecimal one = BigDecimal.valueOf(oneCount * 100).divide(total, 1, RoundingMode.HALF_UP);
            BigDecimal two = BigDecimal.valueOf(twoCount * 100).divide(total, 1, RoundingMode.HALF_UP);
            BigDecimal three = BigDecimal.valueOf(threeCount * 100).divide(total, 1, RoundingMode.HALF_UP);
            BigDecimal four = BigDecimal.valueOf(fourCount * 100).divide(total, 1, RoundingMode.HALF_UP);
            BigDecimal five = BigDecimal.valueOf(100).subtract(one).subtract(two).subtract(three).subtract(four);
            if (five.compareTo(BigDecimal.ZERO) < 0) {
                five = BigDecimal.ZERO;
            }

            respDTO.setOneStarPercent(one);
            respDTO.setTwoStarPercent(two);
            respDTO.setThreeStarPercent(three);
            respDTO.setFourStarPercent(four);
            respDTO.setFiveStarPercent(five);

            BigDecimal score = bookDTO.getScore();
            if (score == null || score.compareTo(BigDecimal.ZERO) == 0) {
                double avg = ratingList.stream().mapToInt(r -> r.getScore() != null ? r.getScore() : 0).average().orElse(0.0);
                score = BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP);
            }
            respDTO.setScore(score);
        }

        Long userId = UserContextHolder.getUserId();
        if (userId != null) {
            ratingList.stream()
                    .filter(r -> userId.equals(r.getUserId()))
                    .findFirst()
                    .ifPresentOrElse(r -> {
                        respDTO.setHasRated(true);
                        respDTO.setUserScore(r.getScore());
                    }, () -> {
                        respDTO.setHasRated(false);
                        respDTO.setUserScore(null);
                    });
        } else {
            respDTO.setHasRated(false);
            respDTO.setUserScore(null);
        }

        return respDTO;
    }
}




