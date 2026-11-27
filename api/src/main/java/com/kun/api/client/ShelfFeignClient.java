package com.kun.api.client;

import com.kun.api.client.fallback.ShelfFeignClientFallbackFactory;
import com.kun.api.dto.shelf.ShelfDTO;
import com.kun.common.core.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 书架服务内部 Feign 声明接口
 */
@FeignClient(value = "shelf-service", contextId = "shelfFeignClient",fallbackFactory = ShelfFeignClientFallbackFactory.class)
public interface ShelfFeignClient {

    /**
     * 查询用户书架与阅读进度信息
     */
    @GetMapping("/inner/shelf/info")
    Result<ShelfDTO> getShelfDTO(@RequestParam("bookId") Long bookId,
                                 @RequestParam("userId") Long userId);

}
