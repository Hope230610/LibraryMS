package com.lms.Model.Dto.Chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CardDTO {
    private String type;       // "book", "borrow_record", "fine", "message"
    private String title;
    private String content;
    // book
    private Long bookId;
    private String author;
    private String isbn;
    private Integer available;
    private java.util.List<String> locations;
    // borrow_record
    private Long recordId;
    private String borrowDate;
    private String dueDate;
    private String status;
    // fine
    private Double amount;
}
