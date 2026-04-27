package com.lms.Service;

import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.InventoryLog;
import java.util.List;

public interface InventoryService {
    // 入库
    void inbound(Long bookId, Integer quantity, String reason);

    // 报废
    void scrap(Long bookId, Integer quantity, String reason);

    // 采购预警
    List<Book> getLowStockBooks(int threshold);

    // 获取库存日志
    List<InventoryLog> getInventoryLogs(Long bookId);

    // 库存盘点（返回所有书籍及库存）
    List<Book> getAllStock();

    // 借阅出库
    void borrowOut(Long bookId, Integer quantity, String reason);
}
