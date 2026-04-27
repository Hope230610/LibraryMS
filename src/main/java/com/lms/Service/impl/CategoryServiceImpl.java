package com.lms.Service.impl;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.BookMapper;
import com.lms.Mapper.CategoryMapper;
import com.lms.Model.Entity.Category;
import com.lms.Service.CategoryService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
public class CategoryServiceImpl implements CategoryService {

    @Resource
    private CategoryMapper categoryMapper;

    @Resource
    private BookMapper bookMapper;

    @Override
    public List<Category> getAllCategories() {
        List<Category> allCategories = categoryMapper.selectCategoryAll();

        // 构建树形结构
        if (allCategories == null || allCategories.isEmpty()) {
            return new ArrayList<>();
        }

        // 如果Category有parentId字段，构建树形结构
        // 否则返回扁平列表
        Map<Long, Category> categoryMap = new HashMap<>();
        List<Category> rootCategories = new ArrayList<>();

        for (Category category : allCategories) {
            category.setChildren(new ArrayList<>());
            categoryMap.put(category.getCategoryId(), category);
        }

        for (Category category : allCategories) {
            if (category.getParentId() == null || category.getParentId() == 0) {
                rootCategories.add(category);
            } else {
                Category parent = categoryMap.get(category.getParentId());
                if (parent != null) {
                    parent.getChildren().add(category);
                } else {
                    // 父分类不存在，作为根分类
                    rootCategories.add(category);
                }
            }
        }

        return rootCategories;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addCategory(Category category) {
        // 检查同一父分类下是否有重名的子分类
        if (category.getCategoryName() == null || category.getCategoryName().isEmpty()) {
            throw new BusinessException("分类名称不能为空");
        }

        List<Category> allCategories = categoryMapper.selectCategoryAll();
        for (Category existing : allCategories) {
            if (existing.getCategoryName().equals(category.getCategoryName())) {
                Long existingParentId = existing.getParentId() != null ? existing.getParentId() : 0L;
                Long newParentId = category.getParentId() != null ? category.getParentId() : 0L;
                if (existingParentId.equals(newParentId)) {
                    throw new BusinessException("同一父分类下不能有重名的子分类");
                }
            }
        }

        // 计算层级和路径
        if (category.getParentId() == null || category.getParentId() == 0) {
            // 一级分类
            category.setLevel(1);
            category.setPath(String.valueOf(category.getCategoryId()));
        } else {
            // 子分类
            Category parent = categoryMapper.selectCategoryById(category.getParentId());
            if (parent == null) {
                throw new BusinessException("父分类不存在");
            }
            if (parent.getLevel() == null) {
                throw new BusinessException("父分类层级数据异常，请检查数据库");
            }
            category.setLevel(parent.getLevel() + 1);
            category.setPath(parent.getPath() + "/" + category.getCategoryId());
        }

        category.setCreateTime(LocalDateTime.now());
        category.setUpdateTime(LocalDateTime.now());
        categoryMapper.insertCategory(category);

        log.info("分类已添加: categoryId={}, categoryName={}, parentId={}",
                category.getCategoryId(), category.getCategoryName(), category.getParentId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCategory(Category category) {
        Category existing = categoryMapper.selectCategoryById(category.getCategoryId());
        if (existing == null) {
            throw new BusinessException("分类不存在");
        }

        // 不能修改"未分类"的名称和父分类（假设categoryId=1是未分类）
        // if (existing.getCategoryId() == L) {
        // throw new BusinessException("不能修改系统预设的\"未分类\"分类");
        // }

        // 如果修改父分类，验证不能移动到自己的子分类下（避免循环引用）
        if (category.getParentId() != null && !category.getParentId().equals(existing.getParentId())) {
            if (isDescendant(category.getCategoryId(), category.getParentId())) {
                throw new BusinessException("不能将分类移动到自己的子分类下");
            }
            // 重新计算层级和路径
            if (category.getParentId() == 0) {
                category.setLevel(1);
                category.setPath(String.valueOf(category.getCategoryId()));
            } else {
                Category parent = categoryMapper.selectCategoryById(category.getParentId());
                if (parent == null) {
                    throw new BusinessException("父分类不存在");
                }
                if (parent.getLevel() == null) {
                    throw new BusinessException("父分类层级数据异常，请检查数据库");
                }
                category.setLevel(parent.getLevel() + 1);
                category.setPath(parent.getPath() + "/" + category.getCategoryId());
            }
        }

        category.setUpdateTime(LocalDateTime.now());
        categoryMapper.updateCategory(category);

        log.info("分类已更新: categoryId={}, categoryName={}", category.getCategoryId(), category.getCategoryName());
    }

    /**
     * 检查targetId是否是sourceId的后代
     */
    private boolean isDescendant(Long sourceId, Long targetId) {
        if (sourceId.equals(targetId)) {
            return true;
        }
        List<Category> allCategories = categoryMapper.selectCategoryAll();
        for (Category cat : allCategories) {
            if (cat.getParentId() != null && cat.getParentId().equals(sourceId)) {
                if (isDescendant(cat.getCategoryId(), targetId)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        Category category = categoryMapper.selectCategoryById(id);
        if (category == null) {
            throw new BusinessException("分类不存在");
        }

        // 不能删除系统预设的"未分类"分类（假设categoryId=1是未分类）
        if (id == 1L) {
            throw new BusinessException("不能删除系统预设的\"未分类\"分类");
        }

        // 查询该分类下的图书数量
        // 这里简化处理，实际应该查询BookMapper
        // int bookCount = bookMapper.countByCategoryId(id);

        // 删除分类前，该分类下的所有图书移动到"未分类"（categoryId=1）
        // 这里简化处理，实际应该更新Book表
        // bookMapper.updateCategoryToDefault(id, 1L);

        // 如有子分类，子分类会上移一级（父ID改为当前分类的父ID）
        List<Category> allCategories = categoryMapper.selectCategoryAll();
        for (Category cat : allCategories) {
            if (cat.getParentId() != null && cat.getParentId().equals(id)) {
                cat.setParentId(category.getParentId());
                // 重新计算层级和路径
                if (cat.getParentId() == null || cat.getParentId() == 0) {
                    cat.setLevel(1);
                    cat.setPath(String.valueOf(cat.getCategoryId()));
                } else {
                    Category newParent = categoryMapper.selectCategoryById(cat.getParentId());
                    if (newParent != null) {
                        if (newParent.getLevel() == null)
                            throw new BusinessException(" 父分类层级数据异常，请检查数据库 ");
                        cat.setLevel(newParent.getLevel() + 1);
                        cat.setPath(newParent.getPath() + "/" + cat.getCategoryId());
                    }
                }
                categoryMapper.updateCategory(cat);
            }
        }

        categoryMapper.deleteCategoryById(id);

        log.info("分类已删除: categoryId={}, categoryName={}", id, category.getCategoryName());
    }
}
