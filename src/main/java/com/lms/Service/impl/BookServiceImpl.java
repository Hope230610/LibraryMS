package com.lms.Service.impl;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.BookCollectionMapper;
import com.lms.Mapper.BookMapper;
import com.lms.Model.Dto.BookDTO;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BookCollection;
import com.lms.Service.BookService;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class BookServiceImpl implements BookService {

    @Resource
    private BookMapper bookMapper;

    @Resource
    private BookCollectionMapper bookCollectionMapper;

    @Override
    public List<Book> queryBooks(String keyword) {
        return bookMapper.selectBooks(keyword);
    }


    @Override
    public Book getBookById(Long id) {
        Book book = bookMapper.selectBookById(id);
        if (book == null) {
            throw new BusinessException("图书不存在");
        }
        return book;
    }

    @Override
    public List<Book> getAllBooks() {
        return bookMapper.selectAllBooks();
    }



    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addBook(BookDTO bookDTO) {
        Book book = new Book();
        BeanUtils.copyProperties(bookDTO, book);
        book.setCreateTime(LocalDateTime.now());
        book.setUpdateTime(LocalDateTime.now());
        bookMapper.insertBook(book);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateBook(Long id, BookDTO bookDTO) {
        Book book = bookMapper.selectBookById(id);
        if (book == null) {
            throw new BusinessException("图书不存在");
        }
        BeanUtils.copyProperties(bookDTO, book);
        book.setBookId(id);
        book.setUpdateTime(LocalDateTime.now());
        bookMapper.updateBook(book);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBook(Long id) {
        bookMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void collectBook(Long bookId) {
        Long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Book book = bookMapper.selectBookById(bookId);
        if (book == null) {
            throw new BusinessException("图书不存在");
        }
        int count = bookCollectionMapper.countByUserIdAndBookId(userId, bookId);
        if (count > 0) {
            throw new BusinessException("已收藏该图书");
        }
        BookCollection collection = BookCollection.builder()
                .userId(userId)
                .bookId(bookId)
                .createTime(LocalDateTime.now())
                .build();
        bookCollectionMapper.insert(collection);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelCollectBook(Long bookId) {
        Long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        bookCollectionMapper.deleteByUserIdAndBookId(userId, bookId);
    }

    @Override
    public List<Book> getMyCollection() {
        Long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return bookMapper.getCollectedBooks(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchImportBooks(List<BookDTO> books) {
        for (BookDTO dto : books) {
            Book book = new Book();
            BeanUtils.copyProperties(dto, book);
            book.setCreateTime(LocalDateTime.now());
            book.setUpdateTime(LocalDateTime.now());
            bookMapper.insertBook(book);
        }
    }
}
