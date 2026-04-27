package com.lms.Service.impl;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.BookCopyMapper;
import com.lms.Mapper.BookMapper;
import com.lms.Mapper.InventoryLogMapper;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BookCopy;
import com.lms.Model.Entity.InventoryLog;
import com.lms.Service.InventoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class InventoryServiceImpl implements InventoryService {

    private final BookMapper bookMapper;
    private final BookCopyMapper bookCopyMapper;
    private final InventoryLogMapper inventoryLogMapper;

    private Long getCurrentUserId() {
        try {
            return (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void inbound(Long bookId, Integer quantity, String reason) {
        if (quantity == null || quantity <= 0) {
            throw new BusinessException("入库数量必须大于0");
        }
        Book book = bookMapper.selectBookById(bookId);
        if (book == null) {
            throw new BusinessException("图书不存在");
        }

        // 更新库存
        book.setStock(book.getStock() + quantity);
        book.setQuantity(book.getQuantity() + quantity);
        book.setUpdateTime(LocalDateTime.now());
        bookMapper.updateBook(book);

        // 生成馆藏副本
        List<BookCopy> copies = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (int i = 0; i < quantity; i++) {
            BookCopy copy = BookCopy.builder()
                    .bookId(bookId)
                    .location(String.format("A-%03d-%03d", bookId, (book.getQuantity() - quantity + i + 1)))
                    .status("AVAILABLE")
                    .createTime(now)
                    .updateTime(now)
                    .build();
            copies.add(copy);
        }
        if (!copies.isEmpty()) {
            bookCopyMapper.batchInsert(copies);
        }

        // 记录日志
        InventoryLog log = InventoryLog.builder()
                .bookId(bookId)
                .type(1) // 入库
                .quantity(quantity)
                .reason(reason)
                .operatorId(getCurrentUserId())
                .createTime(LocalDateTime.now())
                .build();
        inventoryLogMapper.insert(log);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void scrap(Long bookId, Integer quantity, String reason) {
        if (quantity == null || quantity <= 0) {
            throw new BusinessException("报废数量必须大于0");
        }
        Book book = bookMapper.selectBookById(bookId);
        if (book == null) {
            throw new BusinessException("图书不存在");
        }
        if (book.getStock() < quantity) {
            throw new BusinessException("库存不足，无法报废");
        }

        // 更新库存
        book.setStock(book.getStock() - quantity);
        book.setUpdateTime(LocalDateTime.now());
        bookMapper.updateBook(book);

        // 标记副本为报废
        List<BookCopy> copies = bookCopyMapper.selectByBookId(bookId);
        int remain = quantity;
        for (BookCopy copy : copies) {
            if (remain <= 0) {
                break;
            }
            if ("AVAILABLE".equals(copy.getStatus())) {
                bookCopyMapper.updateStatus(copy.getCopyId(), "SCRAPPED");
                remain--;
            }
        }
        if (remain > 0) {
            throw new BusinessException("可用副本不足，无法报废指定数量");
        }

        // 记录日志
        InventoryLog log = InventoryLog.builder()
                .bookId(bookId)
                .type(3) // 报废
                .quantity(quantity)
                .reason(reason)
                .operatorId(getCurrentUserId())
                .createTime(LocalDateTime.now())
                .build();
        inventoryLogMapper.insert(log);
    }

    @Override
    public List<Book> getLowStockBooks(int threshold) {
        return bookMapper.selectLowStockBooks(threshold);
    }

    @Override
    public List<InventoryLog> getInventoryLogs(Long bookId) {
        return inventoryLogMapper.selectByBookId(bookId);
    }

    @Override
    public List<Book> getAllStock() {
        return bookMapper.selectBooks(null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void borrowOut(Long bookId, Integer quantity, String reason) {
        if (quantity == null || quantity <= 0) {
            throw new BusinessException("出库数量必须大于0");
        }
        Book book = bookMapper.selectBookById(bookId);
        if (book == null) {
            throw new BusinessException("图书不存在");
        }
        if (book.getStock() < quantity) {
            throw new BusinessException("库存不足，无法借阅");
        }
        book.setStock(book.getStock() - quantity);
        book.setUpdateTime(LocalDateTime.now());
        bookMapper.updateBook(book);

        InventoryLog log = InventoryLog.builder()
                .bookId(bookId)
                .type(2) // 出库（借阅）
                .quantity(quantity)
                .reason(reason)
                .operatorId(getCurrentUserId())
                .createTime(LocalDateTime.now())
                .build();
        inventoryLogMapper.insert(log);
    }
}
