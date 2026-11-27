package com.kun.service.book.service.user.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.lang.TypeReference;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.api.client.ShelfFeignClient;
import com.kun.api.dto.shelf.ShelfDTO;
import com.kun.common.core.context.UserContextHolder;
import com.kun.common.core.enums.BookOpStatusEnum;
import com.kun.common.core.enums.BookRankTypeEnum;
import com.kun.common.core.enums.CategoryStatusEnum;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.database.page.PageResult;
import com.kun.common.redis.constant.RedisKeyConstants;
import com.kun.common.redis.util.CacheUtil;
import com.kun.service.book.domain.BookInfo;
import com.kun.service.book.domain.Category;
import com.kun.service.book.dto.user.req.BookInfoPageReqDTO;
import com.kun.service.book.dto.user.req.BookRankPageReqDTO;
import com.kun.service.book.dto.user.req.BookSearchPageReqDTO;
import com.kun.service.book.dto.user.resp.BookInfoDetailRespDTO;
import com.kun.service.book.dto.user.resp.BookInfoPageRespDTO;
import com.kun.service.book.mapper.BookInfoMapper;
import com.kun.service.book.mapper.CategoryMapper;
import com.kun.service.book.mq.bo.RatingDelta;
import com.kun.service.book.mq.event.BookClickEvent;
import com.kun.service.book.mq.event.BookRatingUpdateEvent;
import com.kun.service.book.service.user.BookInfoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.common.message.Message;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @author Lenovo
 * @description 针对表【book_info(图书信息主表)】的数据库操作Service实现
 * @createDate 2026-09-25 10:39:19
 */

@Slf4j
@RequiredArgsConstructor
@Service
public class BookInfoServiceImpl extends ServiceImpl<BookInfoMapper, BookInfo> implements BookInfoService {
    private final StringRedisTemplate stringRedisTemplate;


    private final ShelfFeignClient shelfFeignClient;
    private final CacheUtil cacheUtil;
    private final CategoryMapper categoryMapper;
    private final DefaultMQProducer defaultMQProducer;


    @Override
    public PageResult<BookInfoPageRespDTO> queryBookInfoPage(BookInfoPageReqDTO reqDTO) {
        boolean enableCache = reqDTO.getPageNum() <= 5;
        String cacheKey = reqDTO.generateCacheKey();
        String hashKey = String.format(RedisKeyConstants.CACHE_BOOK_PAGE, cacheKey);

        if (enableCache) {

            return cacheUtil.queryWithMutex(
                    hashKey,
                    new TypeReference<PageResult<BookInfoPageRespDTO>>() {
                    },
                    () -> queryBookInfoPage2Db(reqDTO),
                    5L,
                    TimeUnit.MINUTES
            );
        }
        return queryBookInfoPage2Db(reqDTO);
    }

    private PageResult<BookInfoPageRespDTO> queryBookInfoPage2Db(BookInfoPageReqDTO reqDTO) {
        Integer channelId = reqDTO.getChannelId();
        Long categoryId = reqDTO.getCategoryId();
        Integer bookStatus = reqDTO.getBookStatus();
        LambdaQueryWrapper<BookInfo> queryWrapper = new LambdaQueryWrapper<>();
        // 1. 业务硬约束：只展示已上架的书籍 (status = 1)
        queryWrapper.eq(BookInfo::getStatus, BookOpStatusEnum.ON_SHELF.getCode());

        // 2. 分类/频道筛选
        if (categoryId != null && categoryId > 0) {
            // 精确匹配二级分类
            queryWrapper.eq(BookInfo::getCategoryId, categoryId);
        } else if (channelId != null && channelId > 0) {
            // 只选了一级频道 (例如男频/女频)，使用子查询匹配该频道下的所有子分类
            List<Long> childrenCategoryIds = categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                    .select(Category::getId)
                    .eq(Category::getParentId, channelId)
                    .eq(Category::getStatus, CategoryStatusEnum.SHOW.getCode())
            ).stream().map(Category::getId).toList();
            // 只选了一级频道 (例如男频/女频)，使用子查询匹配该频道下的所有子分类
            if (CollUtil.isNotEmpty(childrenCategoryIds)) {
                return PageResult.empty();
            }
            queryWrapper.in(BookInfo::getCategoryId, childrenCategoryIds);
        }

        // 3. 连载状态筛选
        if (bookStatus != null) {
            queryWrapper.eq(BookInfo::getBookStatus, bookStatus);
        }

        if (!StringUtils.hasText(reqDTO.getSortField())) {
            queryWrapper.orderByDesc(BookInfo::getClickCount);
        }

        // 6. 执行分页查询
        Page<BookInfo> page = this.page(reqDTO.toPage(), queryWrapper);

        return PageResult.of(page, bookInfo -> {
            BookInfoPageRespDTO dto = new BookInfoPageRespDTO();
            BeanUtils.copyProperties(bookInfo, dto);
            if (StringUtils.hasText(bookInfo.getTags())) {
                dto.setTags(List.of(bookInfo.getTags().split(",")));
            } else {
                dto.setTags(Collections.emptyList());
            }
            return dto;
        });
    }

    @Override
    public BookInfoDetailRespDTO queryBookInfoDetail(Long id) {
        BookInfoDetailRespDTO bookDetailQueryRespDTO = new BookInfoDetailRespDTO();
        String redisKey = String.format(RedisKeyConstants.BOOK_INFO_PREFIX, id);
        BookInfo bookInfo = cacheUtil.queryWithMutex(redisKey, BookInfo.class, () -> this.getById(id), 2L, TimeUnit.HOURS);
        if (bookInfo == null || !bookInfo.getStatus().equals(BookOpStatusEnum.ON_SHELF.getCode())) {
            throw new BusinessException(ResultCode.BOOK_NOT_FOUND);
        }
        BeanUtil.copyProperties(bookInfo, bookDetailQueryRespDTO);
        if (StringUtils.hasText(bookInfo.getTags())) {
            bookDetailQueryRespDTO.setTags(List.of(bookInfo.getTags().split(",")));
        } else {
            bookDetailQueryRespDTO.setTags(Collections.emptyList());
        }
        BookInfoDetailRespDTO.UserInteract userInteract = new BookInfoDetailRespDTO.UserInteract(false, null, null);
        bookDetailQueryRespDTO.setUserInteract(userInteract);

        Long userId = UserContextHolder.getUserId();
        if (userId == null) {
            return bookDetailQueryRespDTO;
        }
        try {
            ShelfDTO shelfDTO = shelfFeignClient.getShelfDTO(id, userId).checkAndGetData();
            if (shelfDTO != null) {
                userInteract.setIsInBookshelf(shelfDTO.getIsInBookshelf());
                userInteract.setLastReadChapterId(shelfDTO.getLastReadChapterId());
                userInteract.setLastReadChapterName(shelfDTO.getLastReadChapterName());
            }
        } catch (Exception e) {
            log.error("调用书架远程服务失败, bookId={}, userId={}", id, userId, e);
        }

        BookClickEvent event=new BookClickEvent(id, System.currentTimeMillis());
        Message message = new Message("book-topic", "tag-click", JSONUtil.toJsonStr(event).getBytes());

        try {
            defaultMQProducer.sendOneway(message);
        } catch (Exception e) {
            log.error("Mq消息发送失败{}",e.getMessage());
        }
        return bookDetailQueryRespDTO;
    }


    @Override
    public PageResult<BookInfoPageRespDTO> searchBookPage(BookSearchPageReqDTO reqDTO) {
        String keyword = reqDTO.getKeyword();
        if (!StringUtils.hasText(keyword)) {
            throw new BusinessException(ResultCode.SEARCH_KEYWORD_BLANK);
        }
        keyword = keyword.trim();
        LambdaQueryWrapper<BookInfo> queryWrapper = new LambdaQueryWrapper<>();
        // 1. 业务硬约束：只展示已上架的书籍 (status = 1)
        queryWrapper.eq(BookInfo::getStatus, 1);

        if (keyword.length() >= 2) {
            // 使用 BOOLEAN MODE 进行全文检索
            queryWrapper.apply("MATCH(book_name, author_name, tags,description) AGAINST({0} IN BOOLEAN MODE)", keyword);
        } else {
            // 单字搜索降级容错（针对 ngram_token_size = 2 的场景）
            String finalKeyword = keyword;
            queryWrapper.and(wq -> wq.like(BookInfo::getBookName, finalKeyword)
                    .or().like(BookInfo::getAuthorName, finalKeyword)
                    .or().like(BookInfo::getTags, finalKeyword));
        }

        // 6. 执行分页查询
        Page<BookInfo> page = this.page(reqDTO.toPage(), queryWrapper);

        return PageResult.of(page, bookInfo -> {
            BookInfoPageRespDTO dto = new BookInfoPageRespDTO();
            BeanUtils.copyProperties(bookInfo, dto);
            if (StringUtils.hasText(bookInfo.getTags())) {
                dto.setTags(List.of(bookInfo.getTags().split(",")));
            } else {
                dto.setTags(Collections.emptyList());
            }
            return dto;
        });

    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchUpdateBookRating(List<BookRatingUpdateEvent> batchList) {
        Map<Long, RatingDelta> bookDeltaMap = new HashMap<>();
        for (BookRatingUpdateEvent event : batchList) {
            bookDeltaMap.compute(event.getBookId(), (bookId, delta) -> {
                if (delta == null) {
                    return new RatingDelta(event.getUpdateScore(), 1);
                }
                delta.addScore(event.getUpdateScore());
                delta.incrementCount();
                return delta;
            });
        }

        if (bookDeltaMap.isEmpty()) {
            return;
        }
        List<Long> sortedBookIds = new ArrayList<>(bookDeltaMap.keySet());
        Collections.sort(sortedBookIds);
        // 步骤 3：数据库原子批量增量更新（规避并发覆盖更新问题）
        for (Long bookId : sortedBookIds) {
            RatingDelta delta = bookDeltaMap.get(bookId);
            // 使用 MyBatis-Plus setSql 语法，让 MySQL 原子累加并重新计算平均分
            // score = ROUND(total_score / rating_count, 1)
            this.lambdaUpdate()
                    .eq(BookInfo::getId, bookId)
                    .setSql("total_score = IFNULL(total_score, 0) + " + delta.getTotalScoreDelta())
                    .setSql("rating_count = IFNULL(rating_count, 0) + " + delta.getRatingCountDelta())
                    .setSql("score = ROUND((IFNULL(total_score, 0) + " + delta.getTotalScoreDelta() + ") / (IFNULL(rating_count, 0) + " + delta.getRatingCountDelta() + "), 1)")
                    .update();
        }


    }

    @Override
    public void batchUpdateBookCollectCount(Map<Long, Integer> countMap) {
        baseMapper.batchUpdateCollectCount(countMap);
    }

    @Override
    public void updateBookClickBatch(Map<Long, Integer> countMap) {
        baseMapper.batchUpdateClickCount(countMap);
    }
}




