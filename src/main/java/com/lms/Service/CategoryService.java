package com.lms.Service;

import com.lms.Model.Entity.Category;
import java.util.List;


public interface CategoryService {
    List<Category> getAllCategories();
    void addCategory(Category category);
    void updateCategory(Category category);
    void deleteCategory(Long id);
}
