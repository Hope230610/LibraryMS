package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Model.Entity.Category;
import com.lms.Service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/*
     图书分类管理（仅管理员）
*/

@RestController
@RequestMapping("/categories")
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
    public Result<?> addCategory(@RequestBody Category category) {
        categoryService.addCategory(category);
        return Result.success("添加分类成功");
    }


    @Operation(summary = "修改分类信息", description = "修改图书分类信息")
    @PutMapping("/modifyCategory")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    public Result<?> updateCategory(@RequestBody Category category) {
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
