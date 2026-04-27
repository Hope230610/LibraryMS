package com.lms.Mapper;

import com.lms.Model.Entity.BorrowRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@MybatisTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:borrow-record-mapper;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "mybatis.mapper-locations=classpath:Mapper/*.xml"
})
class BorrowRecordMapperTest {

    @Autowired
    private BorrowRecordMapper borrowRecordMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("DROP TABLE IF EXISTS borrow_record");
        jdbcTemplate.execute("""
                CREATE TABLE borrow_record (
                    borrow_record_id BIGINT PRIMARY KEY,
                    user_id BIGINT NOT NULL,
                    book_id BIGINT NOT NULL,
                    copy_id BIGINT,
                    borrow_date DATE,
                    return_date DATE,
                    actual_return_date DATE,
                    status INT,
                    apply_status INT,
                    fine_amount DECIMAL(10, 2),
                    renew_apply_days INT,
                    renew_apply_status INT,
                    renew_count INT,
                    create_time TIMESTAMP,
                    update_time TIMESTAMP
                )
                """);
        jdbcTemplate.update("""
                        INSERT INTO borrow_record (
                            borrow_record_id, user_id, book_id, copy_id, borrow_date, return_date, actual_return_date,
                            status, apply_status, fine_amount, renew_apply_days, renew_apply_status, renew_count,
                            create_time, update_time
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                1L, 2L, 3L, 4L, null, LocalDate.of(2026, 4, 30), null,
                9, 0, null, 7, 0, 0,
                LocalDateTime.of(2026, 4, 19, 12, 0), LocalDateTime.of(2026, 4, 19, 12, 0));
    }

    @Test
    void updateBorrowRecord_persistsBorrowAndReturnDates() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(1L)
                .borrowDate(LocalDate.of(2026, 4, 19))
                .returnDate(LocalDate.of(2026, 5, 19))
                .status(0)
                .applyStatus(1)
                .updateTime(LocalDateTime.of(2026, 4, 19, 13, 0))
                .build();

        borrowRecordMapper.updateBorrowRecord(record);

        BorrowRecord updated = borrowRecordMapper.selectBorrowRecordById(1L);
        assertEquals(LocalDate.of(2026, 4, 19), updated.getBorrowDate());
        assertEquals(LocalDate.of(2026, 5, 19), updated.getReturnDate());
        assertEquals(0, updated.getStatus());
        assertEquals(1, updated.getApplyStatus());
    }

    @Test
    void updateBorrowRecord_clearsRenewApplyDaysWhenRenewIsProcessed() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(1L)
                .returnDate(LocalDate.of(2026, 5, 7))
                .renewApplyStatus(1)
                .renewApplyDays(null)
                .renewCount(1)
                .updateTime(LocalDateTime.of(2026, 4, 19, 14, 0))
                .build();

        borrowRecordMapper.updateBorrowRecord(record);

        BorrowRecord updated = borrowRecordMapper.selectBorrowRecordById(1L);
        assertEquals(LocalDate.of(2026, 5, 7), updated.getReturnDate());
        assertEquals(1, updated.getRenewApplyStatus());
        assertEquals(1, updated.getRenewCount());
        assertNull(updated.getRenewApplyDays());
    }
}
