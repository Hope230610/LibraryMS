package com.lms.Mapper;

import com.lms.Model.Entity.Category;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface CategoryMapper {

    List<Category> selectAll();

    Category selectById(Long id);

    void insertCategory(Category category);

    void updateCategory(Category category);

    void deleteById(Long id);
}
