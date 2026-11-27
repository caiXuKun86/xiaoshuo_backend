package com.kun.service.shelf.service.user.impl;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.api.client.BookFeignClient;
import com.kun.api.dto.book.BookDTO;
import com.kun.common.core.context.UserContextHolder;
import com.kun.common.core.enums.ResultCode;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.shelf.domain.Bookshelf;
import com.kun.service.shelf.domain.ReadHistory;
import com.kun.service.shelf.dto.user.req.ReadHistoryPageReqDTO;
import com.kun.service.shelf.dto.user.resp.ReadHistoryPageRespDTO;
import com.kun.service.shelf.mapper.BookshelfMapper;
import com.kun.service.shelf.mq.message.ReadingProgressSyncEvent;
import com.kun.service.shelf.service.user.ReadHistoryService;
import com.kun.service.shelf.mapper.ReadHistoryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @author Lenovo
 * @description 针对表【read_history(用户阅读历史足迹表)】的数据库操作Service实现
 * @createDate 2026-09-30 20:32:27
 */
@Service
@RequiredArgsConstructor
public class ReadHistoryServiceImpl extends ServiceImpl<ReadHistoryMapper, ReadHistory>
        implements ReadHistoryService {

    private final BookFeignClient bookFeignClient;
    private final ReadHistoryMapper readHistoryMapper;
    private final BookshelfMapper bookshelfMapper;

    @Override
    public PageResult<ReadHistoryPageRespDTO> pageReadHistory(ReadHistoryPageReqDTO reqDTO) {
        Long userId = UserContextHolder.getUserId();
        LambdaQueryWrapper<ReadHistory> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ReadHistory::getUserId, userId);
        // 5. 排序规则：若未传自定义排序，默认按更新时间倒序
        if (!StringUtils.hasText(reqDTO.getSortField())) {
            queryWrapper.orderByDesc(ReadHistory::getLastReadTime);
        }

        // 6. 执行分页查询
        Page<ReadHistory> page = this.page(reqDTO.toPage(), queryWrapper);
        List<ReadHistory> records = page.getRecords();
        Set<Long> bookIds = records.stream().map(ReadHistory::getBookId).collect(Collectors.toSet());
        if (CollUtil.isEmpty(bookIds)) {
            return PageResult.empty();
        }
        Result<List<BookDTO>> result = bookFeignClient.getBookListById(bookIds);
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            throw new BusinessException(ResultCode.UNAVAILABLE_SERVICE, "图书查找失败");
        }
        List<BookDTO> bookDTOList = result.getData();
        Map<Long, BookDTO> bookMap = bookDTOList.stream().collect(Collectors.toMap(BookDTO::getId, b -> b));

        return PageResult.of(page, r -> {
            ReadHistoryPageRespDTO readHistoryPageRespDTO = new ReadHistoryPageRespDTO();
            BookDTO bookDTO = bookMap.get(r.getBookId());
            readHistoryPageRespDTO.setId(r.getId());
            readHistoryPageRespDTO.setBookId(r.getBookId());
            readHistoryPageRespDTO.setBookName(bookDTO.getBookName());
            readHistoryPageRespDTO.setCoverUrl(bookDTO.getCoverUrl());
            readHistoryPageRespDTO.setAuthorName(bookDTO.getAuthorName());
            readHistoryPageRespDTO.setLastReadChapterId(r.getLastReadChapterId());
            readHistoryPageRespDTO.setLastReadChapterIndex(r.getLastReadChapterIndex());
            readHistoryPageRespDTO.setLastReadChapterName(r.getLastReadChapterName());
            readHistoryPageRespDTO.setLastReadParagraph(r.getLastReadParagraph());
            readHistoryPageRespDTO.setReadPercent(r.getReadPercent());
            readHistoryPageRespDTO.setLastReadTime(r.getLastReadTime());
            return readHistoryPageRespDTO;
        });


    }

    @Override
    public void clearReadHistory(List<Long> bookIds) {
        Long userId = UserContextHolder.getUserId();

        if (bookIds == null || CollUtil.isEmpty(bookIds)) {
            this.remove(new LambdaQueryWrapper<ReadHistory>()
                    .eq(ReadHistory::getUserId, userId)
            );
            return;
        }
        int count = readHistoryMapper.deleteByBookIds(bookIds, userId);
        if (count < 1) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchSyncProgress(List<ReadingProgressSyncEvent> batchList) {
        for (ReadingProgressSyncEvent item : batchList) {

            LocalDateTime lastReadTime = Instant.ofEpochMilli(item.getEventTime())
                    .atZone(ZoneId.systemDefault())
                    .toLocalDateTime();                // 根据 userId 和 bookId 更新书架进度，找不到就不更新，绝不会报错
            bookshelfMapper.update(new LambdaUpdateWrapper<Bookshelf>()
                    .eq(Bookshelf::getUserId, item.getUserId())
                    .eq(Bookshelf::getBookId, item.getBookId())
                    .and(w -> w.isNull(Bookshelf::getLastReadTime).or().le(Bookshelf::getLastReadTime, lastReadTime))
                    .set(Bookshelf::getLastReadChapterId, item.getChapterId())
                    .set(Bookshelf::getLastReadChapterIndex, item.getChapterIndex())
                    .set(Bookshelf::getLastReadChapterName, item.getChapterName())
                    .set(Bookshelf::getLastReadParagraph, item.getParagraphIndex())
                    .set(Bookshelf::getReadPercent, item.getReadPercent())
                    .set(Bookshelf::getLastReadTime, lastReadTime)
            );

            // 1. 查一下之前有没有看过这本书
            ReadHistory history = this.lambdaQuery()
                    .eq(ReadHistory::getUserId, item.getUserId())
                    .eq(ReadHistory::getBookId, item.getBookId())
                    .one();

            if (history == null) {
                // 2. 数据库里没有 -> 新增一条记录
                history = new ReadHistory();
                history.setUserId(item.getUserId());
                history.setBookId(item.getBookId());
                history.setLastReadChapterId(item.getChapterId());
                history.setLastReadChapterIndex(item.getChapterIndex());
                history.setLastReadChapterName(item.getChapterName());
                history.setLastReadParagraph(item.getParagraphIndex());
                history.setReadPercent(item.getReadPercent());
                history.setLastReadTime(lastReadTime);

                this.save(history); // 插入
            } else {
                // 3. 数据库里已有 -> 更新进度
                this.lambdaUpdate()
                        .eq(ReadHistory::getId, history.getId())
                        .and(w -> w.isNull(ReadHistory::getLastReadTime).or().le(ReadHistory::getLastReadTime, lastReadTime)).set(ReadHistory::getLastReadChapterId, item.getChapterId())
                        .set(ReadHistory::getLastReadChapterIndex, item.getChapterIndex())
                        .set(ReadHistory::getLastReadChapterName, item.getChapterName())
                        .set(ReadHistory::getLastReadParagraph, item.getParagraphIndex())
                        .set(ReadHistory::getReadPercent, item.getReadPercent())
                        .set(ReadHistory::getLastReadTime, lastReadTime)
                        .update();
            }
        }
    }
}




