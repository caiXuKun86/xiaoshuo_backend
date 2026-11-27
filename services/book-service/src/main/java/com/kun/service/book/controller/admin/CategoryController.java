package com.kun.service.book.controller.admin;

import cn.hutool.core.bean.BeanUtil;
import com.kun.common.core.aop.RequireRole;
import com.kun.common.core.result.Result;
import com.kun.common.database.page.PageResult;
import com.kun.service.book.dto.admin.req.CategoryAddRepDTO;
import com.kun.service.book.dto.admin.req.CategoryUpdateRepDTO;
import com.kun.service.book.dto.admin.req.CategoryPageReqDTO;
import com.kun.service.book.dto.admin.resp.CategoryAddRespDTO;
import com.kun.service.book.dto.admin.resp.CategoryDetailRespDTO;
import com.kun.service.book.dto.admin.resp.CategoryPageRespDTO;
import com.kun.service.book.dto.admin.resp.CategoryTreeRespDTO;
import com.kun.service.book.service.admin.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RequireRole
@RestController("adminCategoryController")
@RequestMapping("/book/admin/category")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping("/tree")
    public Result<List<CategoryTreeRespDTO>> queryCategoryTree() {
        List<CategoryTreeRespDTO> categoriesQueryRespDTO = categoryService.queryCategoryTree();
        return Result.success(categoriesQueryRespDTO);
    }

    @GetMapping("/list")
    public Result<PageResult<CategoryPageRespDTO>> queryCategoryPage(CategoryPageReqDTO categoryPageReqDTO) {
        PageResult<CategoryPageRespDTO> pageResult = categoryService.queryCategoryPage(categoryPageReqDTO);
        return Result.success(pageResult);
    }


    @GetMapping("/{id}")
    public Result<CategoryDetailRespDTO> queryCategoryDetail(@PathVariable Long id) {
        CategoryDetailRespDTO categoryDetailRespDTO = BeanUtil.copyProperties(categoryService.getById(id), CategoryDetailRespDTO.class);
        return Result.success(categoryDetailRespDTO);
    }

    @PostMapping
    public Result<CategoryAddRespDTO> addCategory(@RequestBody CategoryAddRepDTO categoryAddRepDTO) {
        CategoryAddRespDTO categoryAddRespDTO = categoryService.addCategory(categoryAddRepDTO);
        return Result.success(categoryAddRespDTO);
    }

    @PutMapping("/{id}")
    public Result<Void> updateCategory(@PathVariable Long id, @RequestBody CategoryUpdateRepDTO categoryUpdateRepDTO){
        categoryService.updateCategory(id,categoryUpdateRepDTO);
        return Result.success();

    }
    @PatchMapping("/{id}/status")
    public Result<Void> patchCategoryStatus(@PathVariable Long id,Integer status){
        categoryService.patchCategoryStatus(id,status);
        return Result.success();
    }
    @DeleteMapping("/{id}")
    public Result<Void> deleteCategory(@PathVariable Long id){
        categoryService.deleteCategory(id);
        return Result.success();

    }

}
