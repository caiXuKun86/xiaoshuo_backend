package com.kun.service.book.service.user;

import com.baomidou.mybatisplus.extension.service.IService;
import com.kun.service.book.domain.Category;
import com.kun.service.book.dto.user.resp.CategoryTrueRespDTO;

import java.util.List;

/**
* @author Lenovo
* @description 针对表【category(图书分类表)】的数据库操作Service
* @createDate 2026-09-25 10:39:19
*/
public interface CategoryService extends IService<Category> {

    List<CategoryTrueRespDTO> queryCategoryTree();
}
