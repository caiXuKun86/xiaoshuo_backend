package com.kun.service.shelf.service.user.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.api.client.BookFeignClient;
import com.kun.api.dto.book.BookDTO;
import com.kun.api.dto.shelf.ShelfDTO;
import com.kun.common.core.constant.NovelConstants;
import com.kun.common.core.constant.RocketMQConstants;
import com.kun.common.core.context.UserContextHolder;
import com.kun.common.core.enums.BookOpStatusEnum;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.database.page.PageResult;
import com.kun.common.redis.constant.RedisKeyConstants;
import com.kun.service.shelf.domain.Bookshelf;
import com.kun.service.shelf.domain.ReadHistory;
import com.kun.service.shelf.dto.user.req.BookShelfAddReqDTO;
import com.kun.service.shelf.dto.user.req.BookShelfPageReqDTO;
import com.kun.service.shelf.dto.user.req.BookShelfSyncReqDTO;
import com.kun.service.shelf.dto.user.resp.BookShelfAddRespDTO;
import com.kun.service.shelf.dto.user.resp.BookShelfPageRespDTO;
import com.kun.service.shelf.dto.user.resp.BookShelfSyncRespDTO;
import com.kun.service.shelf.dto.user.resp.ReadingProgressQueryRespDTO;
import com.kun.service.shelf.mapper.BookshelfMapper;
import com.kun.service.shelf.mapper.ReadHistoryMapper;
import com.kun.service.shelf.mq.message.BookCollectEvent;
import com.kun.service.shelf.mq.message.ReadingProgressSyncEvent;
import com.kun.service.shelf.service.user.BookshelfService;
import com.kun.service.shelf.service.user.ReadHistoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.common.message.Message;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @author Lenovo
 * @description 针对表【bookshelf(用户书架表)】的数据库操作Service实现
 * @createDate 2026-09-30 20:32:27
 */
@RequiredArgsConstructor
@Service
@Slf4j
public class BookshelfServiceImpl extends ServiceImpl<BookshelfMapper, Bookshelf> implements BookshelfService {

    private final BookFeignClient bookFeignClient;
    private final DefaultMQProducer defaultMQProducer;
    private final StringRedisTemplate stringRedisTemplate;
    private final ReadHistoryMapper readHistoryMapper;
    private final ReadHistoryService readHistoryService;

    @Override
    public PageResult<BookShelfPageRespDTO> pageBookShelfList(BookShelfPageReqDTO bookShelfPageReqDTO) {

        Long userId = UserContextHolder.getUserId();

        LambdaQueryWrapper<Bookshelf> queryWrapper = new LambdaQueryWrapper<Bookshelf>()
                .eq(Bookshelf::getUserId, userId);

        // 若未指定自定义排序字段，默认最后阅读时间倒序排列
        if (!StringUtils.hasText(bookShelfPageReqDTO.getSortField())) {
            queryWrapper.orderByDesc(Bookshelf::getLastReadTime);
        }

        Page<Bookshelf> bookshelfPage = this.page(bookShelfPageReqDTO.toPage(), queryWrapper);
        List<Bookshelf> records = bookshelfPage.getRecords();
        List<Long> bookIds = records.stream().map(Bookshelf::getBookId).toList();
        List<BookDTO> bookDTOList = bookFeignClient.getBookListById(bookIds).checkAndGetData();
        Map<Long, BookDTO> bookDTOMap = bookDTOList.stream().collect(Collectors.toMap(BookDTO::getId, bookDTO -> bookDTO));

        return PageResult.of(bookshelfPage, bookshelf -> {
            BookShelfPageRespDTO dto = new BookShelfPageRespDTO();
            BeanUtils.copyProperties(bookshelf, dto);
            BookDTO bookDTO = bookDTOMap.get(bookshelf.getBookId());
            if (bookDTO != null) {
                dto.setAuthorName(bookDTO.getAuthorName());
                dto.setLatestChapterId(bookDTO.getLatestChapterId());
                dto.setLatestChapterName(bookDTO.getLatestChapterName());
                dto.setLatestChapterTime(bookDTO.getLatestChapterTime());
            }

            return dto;
        });

    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BookShelfAddRespDTO addBook2Shelf(BookShelfAddReqDTO bookShelfAddReqDTO) {
        Long userId = UserContextHolder.getUserId();
        Long bookId = bookShelfAddReqDTO.getBookId();

        BigDecimal readPercent = bookShelfAddReqDTO.getReadPercent();

        if (bookId == null || (readPercent != null && readPercent.doubleValue() > 100.00)) {
            throw new BusinessException(ResultCode.PARAM_INVALID);
        }
        BookDTO bookDTO = bookFeignClient.getBookById(bookId).checkAndGetData();

        if (!bookDTO.getStatus().equals(BookOpStatusEnum.ON_SHELF.getCode())) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND,"图书不存在");
        }

        Long count = this.lambdaQuery()
                .eq(Bookshelf::getBookId, bookId)
                .eq(Bookshelf::getUserId, userId)
                .count();
        if (count > 0) {
            throw new BusinessException(ResultCode.SHELF_ALREADY_EXISTS);
        }
        //MAX_SHELF_CAPACITY
        count = this.lambdaQuery()
                .eq(Bookshelf::getUserId, userId)
                .count();
        if (count >= NovelConstants.MAX_SHELF_CAPACITY) {
            throw new BusinessException(ResultCode.SHELF_CAPACITY_LIMIT);
        }
        Bookshelf bookshelf = BeanUtil.copyProperties(bookShelfAddReqDTO, Bookshelf.class);
        bookshelf.setUserId(userId);
        if (bookshelf.getLastReadChapterId() != null) {
            bookshelf.setLastReadTime(LocalDateTime.now());
            try {
                ReadingProgressSyncEvent event = ReadingProgressSyncEvent.builder()
                        .userId(userId)
                        .bookId(bookId)
                        .chapterId(bookshelf.getLastReadChapterId())
                        .chapterIndex(bookshelf.getLastReadChapterIndex())
                        .chapterName(bookshelf.getLastReadChapterName())
                        .paragraphIndex(bookshelf.getLastReadParagraph())
                        .readPercent(bookshelf.getReadPercent())
                        .eventTime(System.currentTimeMillis())
                        .build();
                String hashKey = String.format(RedisKeyConstants.SHELF_PROGRESS_PREFIX, userId);
                stringRedisTemplate.opsForHash().put(hashKey, String.valueOf(bookId), JSONUtil.toJsonStr(event));
                stringRedisTemplate.expire(hashKey, 14L + RandomUtil.randomLong(1, 5), TimeUnit.DAYS);
            } catch (Exception ignored) {
            }
        }
        boolean save = this.save(bookshelf);
        if (!save) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }

        String bizKey = "collect_" + userId + "_" + bookId + "_" + System.currentTimeMillis();
        BookCollectEvent event = new BookCollectEvent(bookId, 1, System.currentTimeMillis());
        Message message = new Message(
                RocketMQConstants.SHELF_TOPIC,
                RocketMQConstants.SHELF_BOOK_COLLECT_UPDATE_TAG,
                bizKey,
                JSONUtil.toJsonStr(event).getBytes()
        );

        try {
            SendResult sendResult = defaultMQProducer.send(message, RocketMQConstants.DEFAULT_SEND_TIMEOUT_MS);
            if (sendResult.getSendStatus() != SendStatus.SEND_OK) {
                log.error("RocketMQ 发送状态异常: {}", sendResult.getSendStatus());
                throw new BusinessException(ResultCode.UNAVAILABLE_SERVICE, "收藏服务繁忙，请稍后重试");
            }
        } catch (Exception e) {
            log.error("MQ 消息发送失败，触发打分事务回滚, error: {}", e.getMessage());
            // 关键点：抛出业务异常，让数据库的 this.save(newRating) 自动回滚！
            throw new BusinessException(ResultCode.UNAVAILABLE_SERVICE, "收藏服务繁忙，请稍后重试");
        }
        return new BookShelfAddRespDTO(bookId, count.intValue() + 1);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeBook2Shelf(Long bookId) {

        Long userId = UserContextHolder.getUserId();
        Bookshelf bookshelf = this.lambdaQuery()
                .eq(Bookshelf::getBookId, bookId)
                .eq(Bookshelf::getUserId, userId)
                .one();
        if (bookshelf == null) {
            return;
        }
        boolean b = this.removeById(bookshelf.getId());
        if (!b) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }
        String bizKey = "collect_" + userId + "_" + bookId + "_" + System.currentTimeMillis();
        BookCollectEvent event = new BookCollectEvent(bookId, -1, System.currentTimeMillis());
        Message message = new Message(
                RocketMQConstants.SHELF_TOPIC,
                RocketMQConstants.SHELF_BOOK_COLLECT_UPDATE_TAG,
                bizKey,
                JSONUtil.toJsonStr(event).getBytes()
        );

        try {
            SendResult sendResult = defaultMQProducer.send(message, RocketMQConstants.DEFAULT_SEND_TIMEOUT_MS);
            if (sendResult.getSendStatus() != SendStatus.SEND_OK) {
                log.error("RocketMQ 发送状态异常: {}", sendResult.getSendStatus());
                throw new BusinessException(ResultCode.UNAVAILABLE_SERVICE, "收藏服务繁忙，请稍后重试");
            }
        } catch (Exception e) {
            log.error("MQ 消息发送失败，触发打分事务回滚, error: {}", e.getMessage());
            // 关键点：抛出业务异常，让数据库的 this.save(newRating) 自动回滚！
            throw new BusinessException(ResultCode.UNAVAILABLE_SERVICE, "收藏服务繁忙，请稍后重试");
        }

    }

    @Override
    public BookShelfSyncRespDTO syncProgress(BookShelfSyncReqDTO reqDTO) {
        Long userId = UserContextHolder.getUserId();
        // 1. 构建阅读进度对象
        ReadingProgressSyncEvent event = ReadingProgressSyncEvent.builder()
                .userId(userId)
                .bookId(reqDTO.getBookId())
                .chapterId(reqDTO.getChapterId())
                .chapterIndex(reqDTO.getChapterIndex())
                .chapterName(reqDTO.getChapterName())
                .paragraphIndex(reqDTO.getParagraphIndex())
                .readPercent(reqDTO.getReadPercent())
                .eventTime(System.currentTimeMillis())
                .build();
        // 2. 依然第一时间写入 Redis Hash (保证换设备/跨端查询能瞬间读到)
        String hashKey = String.format(RedisKeyConstants.SHELF_PROGRESS_PREFIX, userId);
        stringRedisTemplate.opsForHash().put(hashKey, String.valueOf(reqDTO.getBookId()), JSONUtil.toJsonStr(event));
        stringRedisTemplate.expire(hashKey, 14L + RandomUtil.randomLong(1, 5), TimeUnit.DAYS);
        // 3. 异步发送到 MQ (单向发送/可靠发送，仅需 1~2ms)
        Message message = new Message(
                RocketMQConstants.SHELF_TOPIC,
                RocketMQConstants.SHELF_PROGRESS_SYNC_TAG,
                JSONUtil.toJsonStr(event).getBytes()
        );
        try {
            defaultMQProducer.sendOneway(message);
        } catch (Exception e) {
            log.error("Mq消息发送失败{}",e.getMessage());
        }
        return new BookShelfSyncRespDTO(LocalDateTime.now());
    }

    @Override
    public ReadingProgressQueryRespDTO getProgressByBookId(Long bookId) {
        Long userId = UserContextHolder.getUserId();

        String hashKey = String.format(RedisKeyConstants.SHELF_PROGRESS_PREFIX, userId);

        Object o = stringRedisTemplate.opsForHash().get(hashKey, bookId.toString());
        if (o != null) {
            String s = o.toString();
            if (StrUtil.isNotBlank(s)) {
                ReadingProgressSyncEvent event = JSONUtil.toBean(s, ReadingProgressSyncEvent.class);
                return BeanUtil.copyProperties(event, ReadingProgressQueryRespDTO.class);
            }
        }
        ReadHistory readHistory = readHistoryMapper.selectOne(new LambdaQueryWrapper<ReadHistory>()
                .eq(ReadHistory::getBookId, bookId)
                .eq(ReadHistory::getUserId, userId)
        );
        if (readHistory != null) {
            return BeanUtil.copyProperties(readHistory, ReadingProgressQueryRespDTO.class);

        }
        return null;


    }


    @Override
    public ShelfDTO getShelfByBookId(Long bookId, Long userId) {
        Bookshelf bookshelf = this.lambdaQuery()
                .eq(Bookshelf::getBookId, bookId)
                .eq(Bookshelf::getUserId, userId)
                .one();
        if (bookshelf != null) {
            return ShelfDTO.builder()
                    .isInBookshelf(true)
                    .lastReadChapterId(bookshelf.getLastReadChapterId())
                    .lastReadChapterName(bookshelf.getLastReadChapterName())
                    .build();
        }
        ReadHistory readHistory = readHistoryMapper.selectOne(new LambdaQueryWrapper<ReadHistory>()
                .eq(ReadHistory::getBookId, bookId)
                .eq(ReadHistory::getUserId, userId));
        if (readHistory == null) {
            return ShelfDTO.builder().isInBookshelf(false).build();
        } else {
            return ShelfDTO.builder().isInBookshelf(false)
                    .lastReadChapterName(readHistory.getLastReadChapterName())
                    .lastReadChapterId(readHistory.getLastReadChapterId())
                    .build();
        }

    }
}




