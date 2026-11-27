package com.kun.service.book.controller.writer;

import cn.hutool.core.bean.BeanUtil;
import com.kun.common.core.result.Result;
import com.kun.common.oss.template.OssTemplate;
import com.kun.service.book.dto.writer.req.BookInfoUpdateReqDTO;
import com.kun.service.book.dto.writer.req.BookPublishReqDTO;
import com.kun.service.book.dto.writer.resp.BookInfoDetailRespDTO;
import com.kun.service.book.dto.writer.resp.BookInfoListRespDTO;
import com.kun.service.book.dto.writer.resp.BookPublishRespDTO;
import com.kun.service.book.dto.writer.resp.BookStatsRespDTO;
import com.kun.service.book.service.writer.BookInfoService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController("writerBookInfoController")
@RequestMapping("/book/writer")
@RequiredArgsConstructor
public class BookInfoController {

    private final BookInfoService bookInfoService;
    private final OssTemplate ossTemplate;

    private static final long MAX_FILE_SIZE = 2 * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".webp");
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    @GetMapping("/list")
    public Result<List<BookInfoListRespDTO>> queryMyBookInfoPage() {
        return Result.success(BeanUtil.copyToList(bookInfoService.list(),BookInfoListRespDTO.class));
    }

    @GetMapping("/{bookId}")
    public Result<BookInfoDetailRespDTO> queryBookInfoDetail(@PathVariable Long bookId) {
        BookInfoDetailRespDTO bookInfoDetailRespDTO = bookInfoService.queryBookInfoDetail(bookId);
        return Result.success(bookInfoDetailRespDTO);
    }

    @PostMapping("/publish")
    public Result<BookPublishRespDTO> publishBook(@RequestBody BookPublishReqDTO bookPublishReqDTO) {
        BookPublishRespDTO bookPublishRespDTO = bookInfoService.publishBook(bookPublishReqDTO);
        return Result.success(bookPublishRespDTO);
    }

    @PutMapping("/{bookId}")
    public Result<Void> updateBookInfo(@PathVariable Long bookId, @RequestBody BookInfoUpdateReqDTO bookInfoUpdateReqDTO) {
        bookInfoService.updateBookInfo(bookId, bookInfoUpdateReqDTO);
        return Result.success();
    }

    @PostMapping("/{bookId}/over")
    public Result<Void> overBook(@PathVariable("bookId") Long bookId) {
        bookInfoService.overBook(bookId);
        return Result.success();
    }

    @GetMapping("/dashBoard/stats")
    public Result<BookStatsRespDTO> queryBookStats() {
        BookStatsRespDTO bookStatsRespDTO = bookInfoService.queryBookStats();
        return Result.success(bookStatsRespDTO);
    }

    @PostMapping("/cover/upload")
    public Result<String> uploadCover(@RequestParam("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return Result.fail("上传文件不能为空");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            return Result.fail("封面图片大小不能超过 2MB");
        }
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.contains(".")) {
            return Result.fail("上传文件缺少后缀名");
        }
        String suffix = originalFilename.substring(originalFilename.lastIndexOf(".")).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(suffix)) {
            return Result.fail("仅支持 JPG、PNG、WEBP 格式的图片");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase())) {
            return Result.fail("非法图片格式");
        }
        String objectName = "cover/" + UUID.randomUUID().toString().replace("-", "") + suffix;
        String fileUrl = ossTemplate.uploadFile(objectName, file.getInputStream());
        return Result.success(fileUrl);
    }

}
