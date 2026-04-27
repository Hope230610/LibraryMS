package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Model.Dto.BookDTO;
import com.lms.Model.Dto.BookSearchDTO;
import com.lms.Service.BookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

// 图书模块
@RestController
@RequestMapping("/books")
@Validated
@Tag(name = "图书模块", description = "图书管理相关操作")
@Slf4j
public class BookController {

    @Autowired
    private BookService bookService;

/*
     普通用户可访问部分
*/

    // 普通用户/管理员都能查询图书
    @Operation(summary = "查询图书", description = "根据关键词查询图书")
    @GetMapping("/queryBook")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    public Result<?> listBooks(@RequestParam(required = false) String keyword) {
        return Result.success(bookService.queryBooks(keyword));
    }


    // 查看图书详情（普通用户/管理员都能访问）
    @Operation(summary = "查询图书详情", description = "根据图书ID查询图书详情")
    @GetMapping("/detailBook/{id}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    public Result<?> getBookDetail(@PathVariable Long id) {
        return Result.success(bookService.getBookById(id));
    }

    /*
      仅管理员可访问部分
    */

    // 新增图书（仅管理员）
    @Operation(summary = "新增图书", description = "新增一本图书（仅管理员）")
    @PostMapping("/addBook")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    public Result<?> addBook(@RequestBody BookDTO bookDTO) {
        bookService.addBook(bookDTO);
        return Result.success("新增图书成功");
    }


    // 修改图书信息（仅管理员）
    @Operation(summary = "修改图书", description = "根据图书ID修改图书信息（仅管理员）")
    @PutMapping("/modifyBooks/{id}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    public Result<?> updateBook(@PathVariable Long id, @RequestBody BookDTO bookDTO) {
        bookService.updateBook(id, bookDTO);
        return Result.success("修改图书成功");
    }


    // 删除图书（仅管理员）
    @Operation(summary = "删除图书", description = "根据图书ID删除图书（仅管理员）")
    @DeleteMapping("/deleteBook/{id}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    public Result<?> deleteBook(@PathVariable Long id) {
        bookService.deleteBook(id);
        return Result.success("删除图书成功");
    }


    // 批量导入图书（仅管理员）
    @Operation(summary = "批量导入图书", description = "批量导入图书（仅管理员）")
    @PostMapping("/batchBook")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    public Result<?> batchImportBooks(@RequestBody java.util.List<BookDTO> books) {
        java.util.Map<String, Object> result = bookService.batchImportBooks(books);
        return Result.success(result);
    }

    // 批量导入图书CSV（仅管理员）
    @Operation(summary = "批量导入图书（CSV）", description = "从CSV文件批量导入图书（仅管理员）")
    @PostMapping(value = "/import", consumes = "multipart/form-data")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    public Result<?> importBooksFromCsv(@RequestParam("file") MultipartFile file) {
        java.util.Map<String, Object> result = bookService.importBooksFromCsv(file);
        return Result.success(result);
    }

    // 查询图书副本列表
    @Operation(summary = "查询图书副本列表", description = "查询指定图书的副本列表")
    @GetMapping("/detailBook/{id}/copies")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    public Result<?> getBookCopies(@PathVariable("id") Long bookId) {
        return Result.success(bookService.getBookCopies(bookId));
    }

    // 图书列表高级查询
    @Operation(summary = "图书列表高级查询", description = "支持多条件分页查询")
    @GetMapping("/advancedQueryBook")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    public Result<?> searchBooks(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String status) {
        // 安全审计#3: 分页参数上限
        if (size > 100) size = 100;
        BookSearchDTO searchDto = new BookSearchDTO();
        searchDto.setPage(page);
        searchDto.setSize(size);
        if (keyword != null) {
            searchDto.setTitle(keyword);
            searchDto.setAuthor(keyword);
            searchDto.setIsbn(keyword);
        }
        if (categoryId != null) {
            // 根据categoryId查询category名称
            // 这里简化处理，实际应该查询CategoryMapper
        }
        return Result.success(bookService.searchBooks(searchDto));
    }


    /*
     * 收藏相关接口
     * */


    // 收藏图书
    @Operation(summary = "收藏图书", description = "收藏一本图书")
    @PostMapping("/collectBooks/{bookId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    public Result<?> collectBook(@PathVariable Long bookId) {
        bookService.collectBook(bookId);
        return Result.success("收藏成功");
    }


    // 取消收藏
    @Operation(summary = "取消收藏", description = "取消收藏一本图书")
    @DeleteMapping("/removeCollect/{bookId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    public Result<?> cancelCollectBook(@PathVariable Long bookId) {
        bookService.cancelCollectBook(bookId);
        return Result.success("取消收藏成功");
    }


    // 查看我的收藏
    @Operation(summary = "展示我的收藏", description = "查询当前用户收藏的图书（支持分页）")
    @GetMapping("/collections")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    public Result<?> getMyCollection(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        // 安全审计#3: 分页参数上限
        if (size > 100) size = 100;
        return Result.success(bookService.getMyCollection(page, size));
    }
}
