package com.lms.Model.Dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;

@Data
public class BookDTO {

    private Long bookId;

    private String title;

    private String author;

    private String isbn;

    private Long categoryId;

    private String publisher;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate publicationDate;

    private Integer stock;

    private String description;

    private String cover;
}
