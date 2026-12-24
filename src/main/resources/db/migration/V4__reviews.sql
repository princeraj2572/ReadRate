CREATE TABLE reviews (
	id         BIGINT PRIMARY KEY AUTO_INCREMENT,
	book_id    BIGINT    NOT NULL,
	reader_id  BIGINT    NOT NULL,
	rating     TINYINT   NOT NULL CHECK (rating BETWEEN 1 AND 5),
	body       VARCHAR(5000),
	created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
	updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
	UNIQUE KEY one_review_per_reader (book_id, reader_id),
	KEY by_reader (reader_id, rating),
	KEY by_date (updated_at),
	FOREIGN KEY (book_id) REFERENCES books (id),
	FOREIGN KEY (reader_id) REFERENCES readers (id)
);
