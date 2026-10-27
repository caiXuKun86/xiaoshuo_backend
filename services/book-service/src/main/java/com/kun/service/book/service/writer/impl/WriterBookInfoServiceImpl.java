package com.kun.service.book.service.writer.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.kun.common.core.context.UserContextHolder;
import com.kun.common.core.enums.*;
import com.kun.common.core.exception.BusinessException;
import com.kun.common.database.page.PageResult;
import com.kun.common.oss.constants.OSSConstants;
import com.kun.common.redis.constant.RedisKeyConstants;
import com.kun.common.redis.util.CacheUtil;
import com.kun.service.book.domain.Author;
import com.kun.service.book.domain.BookChapter;
import com.kun.service.book.domain.BookInfo;
import com.kun.service.book.domain.Category;
import com.kun.service.book.dto.writer.req.WriterBookInfoPageReqDTO;
import com.kun.service.book.dto.writer.req.WriterBookInfoUpdateReqDTO;
import com.kun.service.book.dto.writer.req.WriterBookPublishReqDTO;
import com.kun.service.book.dto.writer.resp.WriterBookInfoDetailRespDTO;
import com.kun.service.book.dto.writer.resp.WriterBookInfoPageRespDTO;
import com.kun.service.book.dto.writer.resp.WriterBookPublishRespDTO;
import com.kun.service.book.dto.writer.resp.WriterBookStatsRespDTO;
import com.kun.service.book.mapper.AuthorMapper;
import com.kun.service.book.mapper.BookChapterMapper;
import com.kun.service.book.mapper.BookInfoMapper;
import com.kun.service.book.mapper.CategoryMapper;
import com.kun.service.book.service.writer.WriterBookInfoService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

/**
 * @author Lenovo
 * @description 针对表【book_info(图书信息主表)】的数据库操作Service实现
 * @createDate 2026-09-25 10:39:19
 */

@RequiredArgsConstructor
@Service
public class WriterBookInfoServiceImpl extends ServiceImpl<BookInfoMapper, BookInfo> implements WriterBookInfoService {

    private final CacheUtil cacheUtil;
    private final AuthorMapper authorMapper;
    private final CategoryMapper categoryMapper;
    private final BookChapterMapper bookChapterMapper;

    @Override
    public PageResult<WriterBookInfoPageRespDTO> queryMyBookInfoPage(WriterBookInfoPageReqDTO reqDTO) {

        Integer status = reqDTO.getStatus();
        Integer bookStatus = reqDTO.getBookStatus();
        String keyword = reqDTO.getKeyword();
        Long authorId = getCurrentAuthorId();
        LambdaQueryWrapper<BookInfo> queryWrapper = new LambdaQueryWrapper<>();
        // 1. 业务硬约束：只展示已上架的书籍 (status = 1)
        queryWrapper.eq(status != null, BookInfo::getStatus, status)
                .eq(bookStatus != null, BookInfo::getBookStatus, bookStatus)
                .eq(BookInfo::getAuthorId, authorId);

        queryWrapper.and(StrUtil.isNotBlank(keyword), wq -> wq.like(BookInfo::getBookName, keyword)
                .or().like(BookInfo::getTags, keyword));

        // 5. 排序规则：若未传自定义排序，默认按更新时间倒序
        if (!StringUtils.hasText(reqDTO.getSortField())) {
            queryWrapper.orderByDesc(BookInfo::getLatestChapterTime);
        }

        // 6. 执行分页查询
        Page<BookInfo> page = this.page(reqDTO.toPage(), queryWrapper);

        return PageResult.of(page, bookInfo -> {
            WriterBookInfoPageRespDTO dto = new WriterBookInfoPageRespDTO();
            BeanUtils.copyProperties(bookInfo, dto);
            dto.setCategoryId(bookInfo.getCategoryId() != null ? bookInfo.getCategoryId().longValue() : null);
            dto.setTags(parseTags(bookInfo.getTags()));
            return dto;
        });
    }

    @Override
    public WriterBookInfoDetailRespDTO queryBookInfoDetail(Long bookId) {
        BookInfo bookInfo = validateBookOwnership(bookId);
        WriterBookInfoDetailRespDTO bookInfoDetailRespDTO = new WriterBookInfoDetailRespDTO();

        BeanUtil.copyProperties(bookInfo, bookInfoDetailRespDTO);
        bookInfoDetailRespDTO.setTags(parseTags(bookInfo.getTags()));
        if (bookInfo.getCategoryId() != null) {
            Category category = categoryMapper.selectById(bookInfo.getCategoryId());
            if (category != null) {
                bookInfoDetailRespDTO.setChannelId(category.getParentId());
            }
        }
        return bookInfoDetailRespDTO;
    }

    @Override
    public WriterBookPublishRespDTO publishBook(WriterBookPublishReqDTO bookPublishReqDTO) {

        String bookName = bookPublishReqDTO.getBookName();
        Integer channelId = bookPublishReqDTO.getChannelId();
        Integer categoryId = bookPublishReqDTO.getCategoryId();
        List<String> tags = bookPublishReqDTO.getTags();
        Integer status = bookPublishReqDTO.getStatus() ;
        String coverUrl = bookPublishReqDTO.getCoverUrl();

        if (ObjUtil.hasEmpty(channelId, categoryId, status)) {
            throw new BusinessException(ResultCode.PARAM_INVALID);
        }
        if (StrUtil.isBlank(bookName)) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "书名不能为空");
        }

        if (coverUrl == null) {
            coverUrl = OSSConstants.DEFAULT_COVER_URL;
        }
        Author author = getCurrentAuthor();
        //书名不允许重复
        Long count = this.lambdaQuery()
                .eq(BookInfo::getAuthorId, author.getId())
                .eq(BookInfo::getBookName, bookName)
                .count();
        if (count > 0) {
            throw new BusinessException(ResultCode.BOOK_NAME_REPEAT);
        }
        Category channel = categoryMapper.selectById(channelId);
        Category category = categoryMapper.selectById(categoryId);

        if (channel == null || category == null) {
            throw new BusinessException(ResultCode.CATEGORY_NOT_FOUND);
        }
        if (channelId != null && category.getParentId() != null && !Long.valueOf(channelId).equals(category.getParentId())) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "所选分类与频道不匹配");
        }

        BookInfo bookInfo = new BookInfo();
        BeanUtil.copyProperties(bookPublishReqDTO, bookInfo);
        bookInfo.setBookStatus(BookStatusEnum.SERIALIZING.getCode());
        bookInfo.setTags(CollUtil.isNotEmpty(tags) ? String.join(",", tags) : "");
        bookInfo.setCollectCount(0);
        bookInfo.setScore(new BigDecimal(0));
        bookInfo.setWordCount(0);
        bookInfo.setAuthorId(author.getId());
        bookInfo.setAuthorName(author.getPenName());
        bookInfo.setCategoryName(category.getName());
        boolean save = this.save(bookInfo);
        if (!save) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }
        WriterBookPublishRespDTO bookPublishRespDTO = new WriterBookPublishRespDTO();
        BeanUtil.copyProperties(bookInfo, bookPublishRespDTO);
        bookPublishRespDTO.setTags(tags);
        return bookPublishRespDTO;
    }

    @Override
    public void updateBookInfo(Long bookId, WriterBookInfoUpdateReqDTO bookInfoUpdateReqDTO) {
        BookInfo bookInfo = validateBookOwnership(bookId);
        if (BookOpStatusEnum.BANNED.getCode().equals(bookInfo.getStatus())) {
            throw new BusinessException(ResultCode.BOOK_IS_BANNED);
        }
        String bookName = bookInfoUpdateReqDTO.getBookName();
        Integer channelId = bookInfoUpdateReqDTO.getChannelId();
        Integer categoryId = bookInfoUpdateReqDTO.getCategoryId();
        String coverUrl = bookInfoUpdateReqDTO.getCoverUrl();
        String description = bookInfoUpdateReqDTO.getDescription();
        List<String> tags = bookInfoUpdateReqDTO.getTags();

        // 1. 如果修改了书名，校验同一作者下的书名重复性
        if (StrUtil.isNotBlank(bookName) && !bookName.equals(bookInfo.getBookName())) {
            Long count = this.lambdaQuery()
                    .eq(BookInfo::getAuthorId, bookInfo.getAuthorId())
                    .eq(BookInfo::getBookName, bookName)
                    .ne(BookInfo::getId, bookId)
                    .count();
            if (count > 0) {
                throw new BusinessException(ResultCode.BOOK_NAME_REPEAT);
            }
        }

        // 2. 如果修改了分类，校验分类是否存在并同步更新分类冗余名
        Category category = null;
        if (categoryId != null && !categoryId.equals(bookInfo.getCategoryId())) {
            category = categoryMapper.selectById(categoryId);
            if (category == null) {
                throw new BusinessException(ResultCode.CATEGORY_NOT_FOUND);
            }
            if (channelId != null && category.getParentId() != null && !Long.valueOf(channelId).equals(category.getParentId())) {
                throw new BusinessException(ResultCode.PARAM_INVALID, "所选分类与频道不匹配");
            }
        }

        // 3. 执行动态更新
        boolean update = this.lambdaUpdate()
                .eq(BookInfo::getId, bookId)
                .set(StrUtil.isNotBlank(bookName), BookInfo::getBookName, bookName)
                .set(categoryId != null, BookInfo::getCategoryId, categoryId)
                .set(category != null, BookInfo::getCategoryName, category != null ? category.getName() : null)
                .set(StrUtil.isNotBlank(coverUrl), BookInfo::getCoverUrl, coverUrl)
                .set(StrUtil.isNotBlank(description), BookInfo::getDescription, description)
                .set(tags != null, BookInfo::getTags, tags != null ? (CollUtil.isNotEmpty(tags) ? String.join(",", tags) : "") : null)
                .update();
        if (!update) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);
        }
        cacheUtil.delete(String.format(RedisKeyConstants.BOOK_INFO_PREFIX, bookId));

    }

    @Override
    public void overBook(Long bookId) {

        BookInfo bookInfo = validateBookOwnership(bookId);
        if (BookOpStatusEnum.BANNED.getCode().equals(bookInfo.getStatus())) {
            throw new BusinessException(ResultCode.BOOK_IS_BANNED);
        }
        boolean update = this.lambdaUpdate()
                .set(BookInfo::getBookStatus, BookStatusEnum.FINISHED.getCode())
                .eq(BookInfo::getId, bookId)
                .eq(BookInfo::getBookStatus, BookStatusEnum.SERIALIZING.getCode())
                .update();
        if (!update) {
            throw new BusinessException(ResultCode.OPERATION_FAILED);

        }
        cacheUtil.delete(String.format(RedisKeyConstants.BOOK_INFO_PREFIX, bookId));

    }

    @Override
    public WriterBookStatsRespDTO queryBookStats() {
        Long authorId = getCurrentAuthorId();

        List<BookInfo> bookInfoList = this.lambdaQuery()
                .eq(BookInfo::getAuthorId, authorId)
                .list();

        List<Long> bookIds = bookInfoList.stream().map(BookInfo::getId).toList();
        if (CollUtil.isEmpty(bookInfoList)) {
            return WriterBookStatsRespDTO
                    .builder()
                    .totalBooks(0)
                    .publishedChapters(0)
                    .pendingAuditChapters(0)
                    .totalCollectCount(0L)
                    .totalWordCount(0L)
                    .build();
        }
        long totalWordCount = bookInfoList.stream().mapToLong(BookInfo::getWordCount).sum();
        long totalCollectCount = bookInfoList.stream().mapToInt(BookInfo::getCollectCount).sum();

        Long publishedChapters = bookChapterMapper.selectCount(
                new LambdaQueryWrapper<BookChapter>()
                        .in(CollUtil.isNotEmpty(bookIds), BookChapter::getBookId, bookIds)
                        .eq(BookChapter::getDisplayStatus, ChapterDisplayStatusEnum.PUBLISHED.getCode())
        );
        Long pendingAuditChapters = bookChapterMapper.selectCount(
                new LambdaQueryWrapper<BookChapter>()
                        .in(CollUtil.isNotEmpty(bookIds), BookChapter::getBookId, bookIds)
                        .in(BookChapter::getAuditStatus, ChapterAuditStatusEnum.PUBLISH_AUDIT.getCode(), ChapterAuditStatusEnum.UPDATE_AUDIT.getCode())
        );

        return WriterBookStatsRespDTO
                .builder()
                .totalBooks(bookInfoList.size())
                .publishedChapters(publishedChapters.intValue())
                .pendingAuditChapters(pendingAuditChapters.intValue())
                .totalCollectCount(totalCollectCount)
                .totalWordCount(totalWordCount)
                .build();

    }

    /**
     * 解析标签字符串 (支持逗号分隔与 JSON 数组格式)
     */
    private List<String> parseTags(String tagsStr) {
        if (!StringUtils.hasText(tagsStr)) {
            return Collections.emptyList();
        }
        String t = tagsStr.trim();
        if (t.startsWith("[") && t.endsWith("]")) {
            try {
                return JSONUtil.toList(t, String.class);
            } catch (Exception ignored) {
            }
        }
        return List.of(t.split(","));
    }

    /**
     * 获取当前登录用户的作家
     */
    private Author getCurrentAuthor() {
        Long userId = UserContextHolder.get().getUserId();
        Author author = authorMapper.selectOne(
                new LambdaQueryWrapper<Author>().eq(Author::getUserId, userId)
        );
        if (author == null || author.getStatus() == 0) {
            throw new BusinessException(ResultCode.AUTHOR_BANNED);
        }
        return author;
    }

    /**
     * 获取当前登录用户的作家 ID
     */
    private Long getCurrentAuthorId() {
        return getCurrentAuthor().getId();
    }

    /**
     * 校验当前作品是否属于当前作家
     */
    private BookInfo validateBookOwnership(Long bookId) {
        Long authorId = getCurrentAuthorId();
        BookInfo book = baseMapper.selectById(bookId);
        if (book == null) {
            throw new BusinessException(ResultCode.BOOK_NOT_FOUND);
        }
        // 彻底杜绝水平越权：即使黑客篡改了 bookId 也无法操作他人作品
        if (!book.getAuthorId().equals(authorId)) {
            throw new BusinessException(ResultCode.AUTHOR_NOT_PERMITTED); // 403: 无权操作他人作品
        }
        return book;
    }

}
