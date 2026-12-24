CREATE TABLE readings (
	id          BIGINT PRIMARY KEY AUTO_INCREMENT,
	reader_id   BIGINT NOT NULL,
	book_id     BIGINT NOT NULL,
	started_on  DATE,
	finished_on DATE,
	-- A unique key ignores NULL, so this allows one unfinished reading per book and any number of finished ones.
	is_open     TINYINT GENERATED ALWAYS AS (IF(finished_on IS NULL, 1, NULL)) STORED,
	UNIQUE KEY one_open_reading (reader_id, book_id, is_open),
	KEY by_finish_date (reader_id, finished_on),
	FOREIGN KEY (reader_id) REFERENCES readers (id),
	FOREIGN KEY (book_id) REFERENCES books (id),
	CHECK (finished_on >= started_on)
);
