package com.lms.Service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.lms.Common.PageResult;
import com.lms.Exception.BusinessException;
import com.lms.Mapper.BookCollectionMapper;
import com.lms.Mapper.BookCopyMapper;
import com.lms.Mapper.BookMapper;
import com.lms.Mapper.BookReservationMapper;
import com.lms.Mapper.BorrowRecordMapper;
import com.lms.Mapper.CategoryMapper;
import com.lms.Model.Dto.BookDTO;
import com.lms.Model.Dto.BookSearchDTO;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BookCollection;
import com.lms.Model.Entity.BookCopy;
import com.lms.Model.Entity.BookReservation;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Service.BookService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.beans.BeanUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class BookServiceImpl implements BookService {

    @Resource
    private BookMapper bookMapper;

    @Resource
    private BookCollectionMapper bookCollectionMapper;

    @Resource
    private BookCopyMapper bookCopyMapper;

    @Resource
    private CategoryMapper categoryMapper;

    @Resource
    private BookReservationMapper bookReservationMapper;

    @Resource
    private BorrowRecordMapper borrowRecordMapper;

    @Override
    public List<Book> queryBooks(String keyword) {
        List<Book> list = bookMapper.selectBooks(keyword);
        if (list != null) {
            for (Book book : list) {
                fillBookStats(book);
            }
        }
        return list;
    }

    @Override
    public Book getBookById(Long id) {
        Book book = bookMapper.selectBookById(id);
        if (book == null) {
            throw new BusinessException("图书不存在");
        }
        fillBookStats(book);
        return book;
    }

    @Override
    public List<Book> getAllBooks() {
        return bookMapper.selectAllBooks();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addBook(BookDTO bookDTO) {
        // 验证分类ID是否存在
        if (bookDTO.getCategoryId() != null && categoryMapper.selectCategoryById(bookDTO.getCategoryId()) == null) {
            throw new BusinessException("分类不存在");
        }

        if (bookDTO.getIsbn() != null && !bookDTO.getIsbn().isEmpty()) {
            Book existingBook = bookMapper.selectBookByIsbn(bookDTO.getIsbn());
            if (existingBook != null) {
                throw new BusinessException("ISBN已存在，请勿重复添加同一本书");
            }
        }

        Book book = new Book();
        BeanUtils.copyProperties(bookDTO, book);
        book.setCreateTime(LocalDateTime.now());
        book.setUpdateTime(LocalDateTime.now());

        // 根据stock自动生成对应数量的馆藏副本
        Integer copyCount = bookDTO.getStock() != null ? bookDTO.getStock() : 0;
        if (copyCount < 0) {
            copyCount = 0;
        }
        book.setQuantity(copyCount); // 设置总数量
        book.setStock(copyCount); // 设置库存（初始等于总数）

        bookMapper.insertBook(book);

        // 生成馆藏副本
        if (copyCount > 0 && bookDTO.getIsbn() != null && !bookDTO.getIsbn().isEmpty()) {
            List<BookCopy> copies = new ArrayList<>();
            LocalDateTime now = LocalDateTime.now();
            for (int i = 1; i <= copyCount; i++) {
                // 馆藏编号格式：ISBN-XXX（XXX为3位流水号，从001开始）
                String copyNumber = String.format("%s-%03d", bookDTO.getIsbn(), i);
                BookCopy copy = BookCopy.builder()
                        .bookId(book.getBookId())
                        // 默认按书架 A + 图书ID + 序号生成位置，便于后续人工调整
                        .location(String.format("A-%03d-%03d", book.getBookId(), i))
                        .status("AVAILABLE") // 所有副本初始状态为AVAILABLE（可借）
                        .createTime(now)
                        .updateTime(now)
                        .build();
                copies.add(copy);
            }
            if (!copies.isEmpty()) {
                bookCopyMapper.batchInsert(copies);
                log.info("为图书生成{}个副本: bookId={}, ISBN={}", copyCount, book.getBookId(), bookDTO.getIsbn());
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateBook(Long id, BookDTO bookDTO) {
        Book book = bookMapper.selectBookById(id);
        if (book == null) {
            throw new BusinessException("图书不存在");
        }

        // 不能修改ISBN（ISBN是图书的唯一标识）
        // 可以修改分类、书名、作者、出版社、描述、封面

        // 如果修改分类，验证新分类是否存在
        if (bookDTO.getCategoryId() != null && !bookDTO.getCategoryId().equals(book.getCategoryId())) {
            if (categoryMapper.selectCategoryById(bookDTO.getCategoryId()) == null) {
                throw new BusinessException("分类不存在");
            }
        }

        // 更新图书信息（不修改ISBN）
        if (bookDTO.getTitle() != null) {
            book.setTitle(bookDTO.getTitle());
        }
        if (bookDTO.getAuthor() != null) {
            book.setAuthor(bookDTO.getAuthor());
        }
        if (bookDTO.getPublisher() != null) {
            book.setPublisher(bookDTO.getPublisher());
        }
        if (bookDTO.getCategoryId() != null) {
            book.setCategoryId(bookDTO.getCategoryId());
        }
        if (bookDTO.getDescription() != null) {
            book.setDescription(bookDTO.getDescription());
        }
        if (bookDTO.getCover() != null) {
            book.setCover(bookDTO.getCover());
        }

        book.setBookId(id);
        book.setUpdateTime(LocalDateTime.now());
        bookMapper.updateBook(book);

        // 注意：修改图书信息会影响所有相同ISBN的副本
        // 但这里只是更新了book表，副本表不包含图书的详细信息（title, author等）
        // 如果副本表也需要存储图书信息，需要同时更新副本表
        // 根据API文档，历史借阅记录中的图书信息保持不变（已归档）

        log.info("图书信息已更新: bookId={}, ISBN={}", id, book.getIsbn());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBook(Long id) {
        Book book = bookMapper.selectBookById(id);
        if (book == null) {
            throw new BusinessException("图书不存在");
        }

        // 检查是否有副本正在被借阅或预约
        List<BookCopy> copies = bookCopyMapper.selectByBookId(id);
        for (BookCopy copy : copies) {
            if ("BORROWED".equals(copy.getStatus())) {
                // 检查是否有未归还的借阅记录
                // 这里简化处理，实际应该查询BorrowRecord表
                throw new BusinessException("该图书有副本正在被借阅，无法删除");
            }
            if ("RESERVED".equals(copy.getStatus())) {
                // 检查是否有预约记录
                List<BookReservation> reservations = bookReservationMapper.getByBookId(id);
                if (!reservations.isEmpty()) {
                    throw new BusinessException("该图书有副本正在被预约，无法删除");
                }
            }
        }

        // 安全审计#13: 软删除图书，标记所有副本为SCRAPPED
        for (BookCopy copy : copies) {
            bookCopyMapper.updateStatus(copy.getCopyId(), "SCRAPPED");
        }

        // 安全审计#13: 使用软删除替代硬删除
        bookMapper.softDeleteById(id);

        log.info("图书已软删除: bookId={}, ISBN={}", id, book.getIsbn());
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
    public PageResult getMyCollection(Integer page, Integer size) {
        Long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        // 设置分页参数
        if (page == null || page < 1) {
            page = 1;
        }
        if (size == null || size < 1) {
            size = 10;
        }
        // 安全审计#3: 分页size上限
        if (size > 100) {
            size = 100;
        }

        PageHelper.startPage(page, size);
        List<Book> list = bookMapper.getCollectedBooks(userId);
        PageInfo<Book> pageInfo = new PageInfo<>(list);

        if (list != null) {
            for (Book book : list) {
                fillBookStats(book);
            }
        }

        return new PageResult(pageInfo.getTotal(), pageInfo.getList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchImportBooks(List<BookDTO> books) {
        // 安全审计#10: 批量导入改为全量原子提交，先校验全部再统一入库
        List<Map<String, String>> failureList = new ArrayList<>();

        // 第一阶段：全量校验
        int lineNumber = 0;
        for (BookDTO dto : books) {
            lineNumber++;
            if (dto.getIsbn() == null || dto.getIsbn().isEmpty()) {
                Map<String, String> failure = new HashMap<>();
                failure.put("line", String.valueOf(lineNumber));
                failure.put("isbn", "");
                failure.put("reason", "ISBN不能为空");
                failureList.add(failure);
                continue;
            }

            Book existingBook = bookMapper.selectBookByIsbn(dto.getIsbn());
            if (existingBook != null) {
                Map<String, String> failure = new HashMap<>();
                failure.put("line", String.valueOf(lineNumber));
                failure.put("isbn", dto.getIsbn());
                failure.put("reason", "ISBN已存在");
                failureList.add(failure);
                continue;
            }

            if (dto.getCategoryId() != null && categoryMapper.selectCategoryById(dto.getCategoryId()) == null) {
                Map<String, String> failure = new HashMap<>();
                failure.put("line", String.valueOf(lineNumber));
                failure.put("isbn", dto.getIsbn());
                failure.put("reason", "分类ID不存在");
                failureList.add(failure);
            }
        }

        // 如果存在校验失败项，整批拒绝，保证原子性
        if (!failureList.isEmpty()) {
            Map<String, Object> result = new HashMap<>();
            result.put("successCount", 0);
            result.put("failureList", failureList);
            log.warn("批量导入图书校验失败，整批拒绝: 失败项={}", failureList.size());
            return result;
        }

        // 第二阶段：全量入库（事务内，任一失败则全部回滚）
        for (BookDTO dto : books) {
            addBook(dto);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("successCount", books.size());
        result.put("failureList", failureList);
        log.info("批量导入图书完成: 成功={}", books.size());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> importBooksFromCsv(MultipartFile file) {
        // H1: 文件类型校验 — 仅允许 CSV 文件
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".csv")) {
            throw new BusinessException("仅支持CSV文件格式");
        }
        String contentType = file.getContentType();
        if (contentType != null
                && !contentType.equals("text/csv")
                && !contentType.equals("application/vnd.ms-excel")
                && !contentType.equals("application/octet-stream")) {
            throw new BusinessException("文件类型不合法，仅支持CSV");
        }

        // 检查文件大小（最大10MB）
        long maxSize = 10L * 1024 * 1024; // 10MB
        if (file.getSize() > maxSize) {
            throw new BusinessException("文件大小超过10MB限制");
        }

        List<BookDTO> bookDTOList = new ArrayList<>();
        List<Map<String, String>> failureList = new ArrayList<>();
        int lineNumber = 0;

        // 第一阶段：解析CSV文件，将所有记录转换为BookDTO列表，校验必要字段
        try (InputStreamReader reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8);
                CSVParser csvParser = new CSVParser(reader, CSVFormat.DEFAULT.builder()
                        .setHeader()
                        .setIgnoreHeaderCase(true)
                        .setTrim(true)
                        .build())) {

            for (CSVRecord record : csvParser) {
                lineNumber++;
                BookDTO bookDTO = new BookDTO();

                // 解析CSV记录
                if (record.isMapped("title"))
                    bookDTO.setTitle(record.get("title"));
                if (record.isMapped("author"))
                    bookDTO.setAuthor(record.get("author"));
                if (record.isMapped("isbn"))
                    bookDTO.setIsbn(record.get("isbn"));
                if (record.isMapped("category_id")) {
                    try {
                        bookDTO.setCategoryId(Long.parseLong(record.get("category_id")));
                    } catch (NumberFormatException e) {
                        bookDTO.setCategoryId(null);
                    }
                }
                if (record.isMapped("publisher"))
                    bookDTO.setPublisher(record.get("publisher"));
                if (record.isMapped("publication_date")) {
                    try {
                        bookDTO.setPublicationDate(java.time.LocalDate.parse(record.get("publication_date")));
                    } catch (Exception e) {
                        // 日期解析失败，设为null
                    }
                }
                if (record.isMapped("stock")) {
                    try {
                        bookDTO.setStock(Integer.parseInt(record.get("stock")));
                    } catch (NumberFormatException e) {
                        bookDTO.setStock(0);
                    }
                }
                if (record.isMapped("description"))
                    bookDTO.setDescription(record.get("description"));
                if (record.isMapped("cover"))
                    bookDTO.setCover(record.get("cover"));

                // 校验必要字段：ISBN不能为空
                if (bookDTO.getIsbn() == null || bookDTO.getIsbn().isEmpty()) {
                    Map<String, String> failure = new HashMap<>();
                    failure.put("line", String.valueOf(lineNumber));
                    failure.put("isbn", "");
                    failure.put("reason", "ISBN不能为空");
                    failureList.add(failure);
                    continue;
                }

                bookDTOList.add(bookDTO);
            }
        } catch (Exception e) {
            throw new BusinessException("CSV文件解析失败: " + e.getMessage());
        }

        // 如果解析阶段存在校验失败项，整批拒绝
        if (!failureList.isEmpty()) {
            Map<String, Object> result = new HashMap<>();
            result.put("successCount", 0);
            result.put("failureList", failureList);
            log.warn("CSV导入图书解析校验失败，整批拒绝: 失败项={}", failureList.size());
            return result;
        }

        // 第二阶段：调用batchImportBooks统一校验和入库（事务内，任一失败则全部回滚）
        return batchImportBooks(bookDTOList);
    }

    @Override
    public List<BookCopy> getBookCopies(Long bookId) {
        return bookCopyMapper.selectByBookId(bookId);
    }

    @Override
    public PageResult searchBooks(BookSearchDTO searchDto) {
        // 安全审计#3: 分页参数校验与上限
        if (searchDto.getPage() == null || searchDto.getPage() < 1) {
            searchDto.setPage(1);
        }
        if (searchDto.getSize() == null || searchDto.getSize() < 1) {
            searchDto.setSize(10);
        }
        if (searchDto.getSize() > 100) {
            searchDto.setSize(100);
        }
        PageHelper.startPage(searchDto.getPage(), searchDto.getSize());
        List<Book> list = bookMapper.selectByCondition(searchDto);
        if (list != null) {
            for (Book book : list) {
                fillBookStats(book);
            }
        }
        PageInfo<Book> pageInfo = new PageInfo<>(list);
        return new PageResult(pageInfo.getTotal(), pageInfo.getList());
    }

    private void fillBookStats(Book book) {
        if (book == null || book.getBookId() == null) {
            return;
        }

        Integer total = bookCopyMapper.countByBookId(book.getBookId());
        Integer available = bookCopyMapper.countByBookIdAndStatus(book.getBookId(), "AVAILABLE");
        Integer borrowed = bookCopyMapper.countByBookIdAndStatus(book.getBookId(), "BORROWED");

        log.info("fillBookStats: bookId={}, total={}, available={}, borrowed={}",
                book.getBookId(), total, available, borrowed);

        book.setTotalCopies(total == null ? 0 : total);
        book.setAvailableCopies(available == null ? 0 : available);
        book.setBorrowedCopies(borrowed == null ? 0 : borrowed);

        List<BookReservation> reservations = bookReservationMapper.getByBookId(book.getBookId());
        int queueLength = 0;
        if (reservations != null) {
            for (BookReservation reservation : reservations) {
                if ("PENDING".equals(reservation.getStatus()) || "NOTIFIED".equals(reservation.getStatus())) {
                    queueLength++;
                }
            }
        }
        book.setReservationQueueLength(queueLength);
    }
}
