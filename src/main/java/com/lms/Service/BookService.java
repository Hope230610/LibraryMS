package com.lms.Service;

import com.lms.Common.PageResult;
import com.lms.Model.Dto.BookDTO;
import com.lms.Model.Dto.BookSearchDTO;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BookCopy;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

//  图书服务接口
//  提供图书查询、管理和收藏等功能
public interface BookService {

    // ==================== 图书查询 ====================

    //  根据关键词查询图书列表   keyword 查询关键词（可匹配书名、作者、ISBN等）  return 图书列表
    List<Book> queryBooks(String keyword);

    //  根据ID查询图书详情  id 图书ID  return 图书信息
    Book getBookById(Long id);

    //  获取所有图书  return 所有图书列表
    List<Book> getAllBooks();

    // ==================== 图书管理 ====================

    //  添加新图书  bookDTO 图书信息DTO
    void addBook(BookDTO bookDTO);

    //  更新图书信息  id 图书ID  bookDTO 更新后的图书信息DTO
    void updateBook(Long id, BookDTO bookDTO);

    //  删除图书  id 图书ID
    void deleteBook(Long id);

    //  批量导入图书  books 图书信息DTO列表  return 成功数量和失败列表
    Map<String, Object> batchImportBooks(List<BookDTO> books);
    
    //  从CSV文件批量导入图书  return 成功数量和失败列表
    Map<String, Object> importBooksFromCsv(MultipartFile file);

    //  查询图书副本列表
    List<BookCopy> getBookCopies(Long bookId);

    //  图书列表高级查询
    PageResult searchBooks(BookSearchDTO searchDto);

    // ==================== 图书收藏 ====================

    //  收藏图书  bookId 图书ID
    void collectBook(Long bookId);

    //  取消收藏图书  bookId 图书ID
    void cancelCollectBook(Long bookId);

    //  获取当前用户的收藏图书列表（支持分页）  return 分页结果
    PageResult getMyCollection(Integer page, Integer size);
}
