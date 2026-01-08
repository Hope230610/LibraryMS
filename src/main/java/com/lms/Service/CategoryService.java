package com.lms.Service;

import com.lms.Model.Entity.Category;
import java.util.List;


public interface CategoryService {

    // ==================== 分类管理 ====================

    // 获取所有分类  return 分类列表
    List<Category> getAllCategories();

    // 添加分类  category 分类实体
    void addCategory(Category category);

    // 更新分类  category 分类实体
    void updateCategory(Category category);

    // 删除分类  id 分类ID
    void deleteCategory(Long id);
}
