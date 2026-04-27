package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Exception.BusinessException;
import com.lms.Model.Dto.CategoryDTO;
import com.lms.Model.Entity.Category;
import com.lms.Service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/*
     图书分类管理（仅管理员）
*/

@RestController
@RequestMapping("/categories")
@RequiredArgsConstructor
@Tag(name = "图书分类管理", description = "图书分类相关接口")
public class CategoryController {

    @Resource
    private CategoryService categoryService;

    // 获取所有分类
    @Operation(summary = "查询所有分类", description = "获取所有图书分类")
    @GetMapping("/getAllCategories")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    public Result<?> listCategories() {
        return Result.success(categoryService.getAllCategories());
    }

    @Operation(summary = "增加新分类", description = "增加图书分类")
    @PostMapping("/addCategory")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    public Result<?> addCategory(@Valid @RequestBody CategoryDTO dto) {
        Category category = new Category();
        category.setCategoryName(dto.getCategoryName());
        categoryService.addCategory(category);
        return Result.success("添加分类成功");
    }

    @Operation(summary = "修改分类信息", description = "修改图书分类信息")
    @PutMapping("/modifyCategory")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    public Result<?> updateCategory(@Valid @RequestBody CategoryDTO dto) {
        if (dto.getCategoryId() == null) {
            throw new BusinessException("分类ID不能为空");
        }
        Category category = new Category();
        category.setCategoryId(dto.getCategoryId());
        category.setCategoryName(dto.getCategoryName());
        categoryService.updateCategory(category);
        return Result.success("修改分类成功");
    }

    @DeleteMapping("/deleteCategory/{id}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    public Result<?> deleteCategory(@PathVariable Long id) {
        categoryService.deleteCategory(id);
        return Result.success("删除分类成功");
    }
}
