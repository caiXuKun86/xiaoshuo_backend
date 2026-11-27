package com.kun.service.book.service.user.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.api.client.UserFeignClient;
import com.kun.api.dto.user.UserAssetsUpdateDTO;
import com.kun.api.dto.user.UserDTO;
import com.kun.common.core.context.UserContextHolder;
import com.kun.common.core.enums.*;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.oss.template.OssTemplate;
import com.kun.common.oss.util.ChapterPathUtils;
import com.kun.common.redis.constant.RedisKeyConstants;
import com.kun.common.redis.util.CacheUtil;
import com.kun.service.book.domain.Author;
import com.kun.service.book.domain.BookChapter;
import com.kun.service.book.domain.BookInfo;
import com.kun.service.book.domain.UserChapterUnlock;
import com.kun.service.book.dto.user.req.ChapterExchangeReqDTO;
import com.kun.service.book.dto.user.resp.ChapterDetailRespDTO;
import com.kun.service.book.dto.user.resp.ChapterExchangeRespDTO;
import com.kun.service.book.dto.user.resp.ChapterListRespDTO;
import com.kun.service.book.mapper.AuthorMapper;
import com.kun.service.book.mapper.BookChapterMapper;
import com.kun.service.book.mapper.BookInfoMapper;
import com.kun.service.book.mapper.UserChapterUnlockMapper;
import com.kun.service.book.service.user.BookChapterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.aop.framework.AopContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * @author Lenovo
 * @description 针对表【book_chapter(章节目录表)】的数据库操作Service实现
 * @createDate 2026-09-25 10:39:19
 */

@Slf4j
@RequiredArgsConstructor
@Service
public class BookChapterServiceImpl extends ServiceImpl<BookChapterMapper, BookChapter> implements BookChapterService {

    private final OssTemplate ossTemplate;
    private final BookInfoMapper bookInfoMapper;
    private final UserChapterUnlockMapper userChapterUnlockMapper;
    private final RedissonClient redissonClient;
    private final UserFeignClient userFeignClient;
    private final AuthorMapper authorMapper;
    private final CacheUtil cacheUtil;

    @Override
    public ChapterDetailRespDTO queryChapterDetail(Long bookId, Long chapterId) {
        BookInfo bookInfo = bookInfoMapper.selectById(bookId);
        if (bookInfo == null || !bookInfo.getStatus().equals(BookOpStatusEnum.ON_SHELF.getCode())) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "图书不存在");
        }
        BookChapter bookChapter = this.getById(chapterId);
        if (!ChapterDisplayStatusEnum.PUBLISHED.getCode().equals(bookChapter.getDisplayStatus())) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "章节未发布或已下架");
        }
        ChapterDetailRespDTO chapterDetailRespDTO = new ChapterDetailRespDTO();
        BeanUtil.copyProperties(bookChapter, chapterDetailRespDTO);
        chapterDetailRespDTO.setChapterId(bookChapter.getId());
        chapterDetailRespDTO.setRequiredPoints(null);
        BookChapter preChapter = this.lambdaQuery()
                .eq(BookChapter::getBookId, bookChapter.getBookId())
                .eq(BookChapter::getDisplayStatus, ChapterDisplayStatusEnum.PUBLISHED.getCode())
                .eq(BookChapter::getChapterIndex, bookChapter.getChapterIndex() - 1)
                .select(BookChapter::getId)
                .one();

        BookChapter nextChapter = this.lambdaQuery()
                .eq(BookChapter::getBookId, bookChapter.getBookId())
                .eq(BookChapter::getDisplayStatus, ChapterDisplayStatusEnum.PUBLISHED.getCode())
                .eq(BookChapter::getChapterIndex, bookChapter.getChapterIndex() + 1)
                .select(BookChapter::getId)
                .one();

        if (preChapter != null) {
            chapterDetailRespDTO.setPrevChapterId(preChapter.getId());
        }
        if (nextChapter != null) {
            chapterDetailRespDTO.setNextChapterId(nextChapter.getId());
        }

        if (ChapterChargeEnum.CHARGE.getCode().equals(bookChapter.getIsCharge())) {
            Long userId = UserContextHolder.getUserId();
            if (userId == null) {
                chapterDetailRespDTO.setIsLocked(true);
                chapterDetailRespDTO.setNeedLogin(true);
                return chapterDetailRespDTO;
            }

            if (!isUnlockChapter(bookInfo, userId, chapterId)) {
                chapterDetailRespDTO.setIsLocked(true);
                chapterDetailRespDTO.setNeedLogin(false);
                chapterDetailRespDTO.setRequiredPoints(bookChapter.getRequiredPoints());
                return chapterDetailRespDTO;
            } else {
                chapterDetailRespDTO.setIsLocked(false);
            }
        } else {
            chapterDetailRespDTO.setIsLocked(false);
        }
        String content = ossTemplate.readChapterContent(ChapterPathUtils.toPublishPath(bookChapter.getOssPath()));

        chapterDetailRespDTO.setContent(content);
        return chapterDetailRespDTO;


    }

    @Override
    public ChapterExchangeRespDTO exchangeChapter(ChapterExchangeReqDTO chapterExchangeReqDTO) {
        Long bookId = chapterExchangeReqDTO.getBookId();
        Long chapterId = chapterExchangeReqDTO.getChapterId();
        Long userId = UserContextHolder.getUserId();

        BookInfo bookInfo = bookInfoMapper.selectById(bookId);
        if (bookInfo == null || !bookInfo.getStatus().equals(BookOpStatusEnum.ON_SHELF.getCode())) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "图书不存在");
        }
        BookChapter bookChapter = this.getById(chapterId);
        if (bookChapter == null || !bookChapter.getBookId().equals(bookId)) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "章节不存在");
        }
        if (ChapterChargeEnum.FREE.getCode().equals(bookChapter.getIsCharge())) {
            throw new BusinessException(ResultCode.CHAPTER_IS_FREE);

        }
        RLock lock = redissonClient.getLock(String.format(RedisKeyConstants.LOCK_EXCHANGE_CHAPTER, userId, chapterId));
        ChapterExchangeRespDTO chapterExchangeRespDTO = new ChapterExchangeRespDTO();
        try {
            boolean b = lock.tryLock();
            if (!b) {
                throw new BusinessException(ResultCode.REQUEST_RATE_LIMIT);
            }
            if (isUnlockChapter(bookInfo, userId, chapterId)) {
                throw new BusinessException(ResultCode.CHAPTER_ALREADY_UNLOCKED);
            }
            UserDTO userDTO = userFeignClient.getUserById(userId).checkAndGetData();

            if (userDTO.getPointBalance() < bookChapter.getRequiredPoints()) {
                throw new BusinessException(ResultCode.PAY_INSUFFICIENT_POINTS);
            }
            ((BookChapterService) AopContext.currentProxy()).doExchangeChapter(userId, bookChapter, bookInfo);
            chapterExchangeRespDTO.setBookId(bookId);
            chapterExchangeRespDTO.setChapterId(chapterId);
            chapterExchangeRespDTO.setChapterName(bookChapter.getChapterName());
            chapterExchangeRespDTO.setChapterIndex(bookChapter.getChapterIndex());
            chapterExchangeRespDTO.setCostPoints(bookChapter.getRequiredPoints());
            chapterExchangeRespDTO.setRemainingPoints(userDTO.getPointBalance() - bookChapter.getRequiredPoints());
            chapterExchangeRespDTO.setUnlockedTime(LocalDateTime.now());
            return chapterExchangeRespDTO;
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }

    }

    @Override
    public List<ChapterListRespDTO> queryBookChapterList(Long bookId, String sortOrder) {
        String key = String.format(RedisKeyConstants.CACHE_BOOK_CATALOG, bookId, sortOrder);
        return cacheUtil.queryListWithMutex(key, ChapterListRespDTO.class, () -> {
            BookInfo bookInfo = bookInfoMapper.selectById(bookId);
            if (bookInfo == null || !bookInfo.getStatus().equals(BookOpStatusEnum.ON_SHELF.getCode())) {
                throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "图书不存在");
            }
            if (!sortOrder.equals("ASC") && !sortOrder.equals("DESC")) {
                throw new BusinessException(ResultCode.PARAM_INVALID);
            }
            List<BookChapter> bookChapterList = this.lambdaQuery()
                    .eq(BookChapter::getBookId, bookInfo.getId())
                    .eq(BookChapter::getDisplayStatus, ChapterDisplayStatusEnum.PUBLISHED.getCode())
                    .orderBy(true, sortOrder.equals("ASC"), BookChapter::getChapterIndex)
                    .list();
            return BeanUtil.copyToList(bookChapterList, ChapterListRespDTO.class);
        }, 2L, TimeUnit.HOURS);


    }


    @Transactional(rollbackFor = Exception.class)
    public void doExchangeChapter(long userId, BookChapter bookChapter, BookInfo bookInfo) {

        UserChapterUnlock userChapterUnlock = new UserChapterUnlock();
        userChapterUnlock.setUserId(userId); // 别忘了存 userId
        userChapterUnlock.setChapterId(bookChapter.getId());
        userChapterUnlock.setBookId(bookInfo.getId());
        userChapterUnlock.setCostPoints(bookChapter.getRequiredPoints());

        int insert = userChapterUnlockMapper.insert(userChapterUnlock);
        if (insert < 1) {
            throw new BusinessException(ResultCode.OPERATION_FAILED, "新增解锁记录失败");
        }

        // 组装远程扣积分参数
        UserAssetsUpdateDTO updateDTO = new UserAssetsUpdateDTO();
        updateDTO.setUserId(userId);
        updateDTO.setBalanceChange(-bookChapter.getRequiredPoints()); // 注意：扣减积分通常是负数
        updateDTO.setBizId(bookChapter.getId());
        updateDTO.setChangeType(AssetChangeTypeEnum.CHAPTER_EXCHANGE.getCode());
        updateDTO.setTitle(String.format("兑换<<%s>>第 %d 章: %s",
                bookInfo.getBookName(), bookChapter.getChapterIndex(), bookChapter.getChapterName()));
        updateDTO.setOrderNo("EXCHANGE_" + userId + "_" + bookChapter.getId());

        userFeignClient.updateUserAsset(updateDTO).checkAndGetData();


    }


    private boolean isUnlockChapter(BookInfo bookInfo, long userId, long chapterId) {
        Author author = authorMapper.selectOne(new LambdaQueryWrapper<Author>().eq(Author::getUserId, userId));
        if (author != null && bookInfo.getAuthorId().equals(author.getId())) {
            return true;
        }
        Long count = userChapterUnlockMapper.selectCount(new LambdaQueryWrapper<UserChapterUnlock>()
                .eq(UserChapterUnlock::getUserId, userId)
                .eq(UserChapterUnlock::getChapterId, chapterId)
        );
        return count > 0;
    }


}




