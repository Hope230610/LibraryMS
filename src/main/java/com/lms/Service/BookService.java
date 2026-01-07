package com.lms.Service;

import com.lms.Model.Dto.BookDTO;
import com.lms.Model.Entity.Book;

import java.util.List;

public interface BookService {

    List<Book> queryBooks(String keyword);

    Book getBookById(Long id);

    void addBook(BookDTO bookDTO);

    void updateBook(Long id, BookDTO bookDTO);

    void deleteBook(Long id);

    void collectBook(Long bookId);

    void cancelCollectBook(Long bookId);

    List<Book> getMyCollection();

    void batchImportBooks(List<BookDTO> books);
}
