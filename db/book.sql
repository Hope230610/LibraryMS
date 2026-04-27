CREATE TABLE IF NOT EXISTS book (
    book_id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Book ID',
    title VARCHAR(255) NOT NULL COMMENT 'Book title',
    author VARCHAR(255) COMMENT 'Author',
    isbn VARCHAR(50) COMMENT 'ISBN',
    category_id BIGINT COMMENT 'Category ID',
    category_name VARCHAR(100) COMMENT 'Category name cache',
    publisher VARCHAR(255) COMMENT 'Publisher',
    publication_date DATE COMMENT 'Publication date',
    stock INT DEFAULT 0 COMMENT 'Stock',
    description TEXT COMMENT 'Description',
    quantity INT DEFAULT 0 COMMENT 'Total quantity',
    cover VARCHAR(255) COMMENT 'Cover image path',
    deleted INT DEFAULT 0 COMMENT 'Soft-delete flag: 0 active, 1 deleted',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT 'Created at',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Updated at'
) ENGINE=InnoDB COMMENT='Book table';
