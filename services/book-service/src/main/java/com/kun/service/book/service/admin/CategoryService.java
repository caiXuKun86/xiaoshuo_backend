package com.kun.service.book.service.admin;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.common.database.page.PageResult;
import com.kun.service.book.domain.Category;
import com.kun.service.book.dto.admin.req.CategoryAddRepDTO;
import com.kun.service.book.dto.admin.req.CategoryUpdateRepDTO;
import com.kun.service.book.dto.admin.req.CategoryPageReqDTO;
import com.kun.service.book.dto.admin.resp.CategoryAddRespDTO;
import com.kun.service.book.dto.admin.resp.CategoryPageRespDTO;
import com.kun.service.book.dto.admin.resp.CategoryTreeRespDTO;

import java.util.List;

/**
 * @author Lenovo
 * @description 针对表【category(图书分类表)】的数据库操作Service
 * @createDate 2026-09-25 10:39:19
 */
public interface CategoryService extends IService<Category> {

    List<CategoryTreeRespDTO> queryCategoryTree();

    PageResult<CategoryPageRespDTO> queryCategoryPage(CategoryPageReqDTO categoryPageReqDTO);

    CategoryAddRespDTO addCategory(CategoryAddRepDTO categoryAddRepDTO);

    void updateCategory(Long id,CategoryUpdateRepDTO categoryUpdateRepDTO);

    void patchCategoryStatus(Long id, Integer status);

    void deleteCategory(Long id);
}
