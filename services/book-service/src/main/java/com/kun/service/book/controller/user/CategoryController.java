package com.kun.service.book.controller.user;

import com.kun.common.core.result.Result;
import com.kun.service.book.dto.user.resp.CategoryTrueRespDTO;
import com.kun.service.book.service.user.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/book/category")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public Result<List<CategoryTrueRespDTO>> queryCategoryTree() {
        List<CategoryTrueRespDTO> categoriesQueryRespDTO = categoryService.queryCategoryTree();
        return Result.success(categoriesQueryRespDTO);
    }

}
