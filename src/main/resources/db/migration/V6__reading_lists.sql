CREATE TABLE reading_lists (
	id         BIGINT PRIMARY KEY AUTO_INCREMENT,
	reader_id  BIGINT      NOT NULL,
	name       VARCHAR(80) NOT NULL,
	is_public  BOOLEAN     NOT NULL DEFAULT FALSE,
	is_default BOOLEAN     NOT NULL DEFAULT FALSE, -- "Want to read": everyone has it and it cannot be renamed or deleted
	created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
	UNIQUE KEY one_name_per_reader (reader_id, name),
	FOREIGN KEY (reader_id) REFERENCES readers (id)
);

CREATE TABLE list_books (
	list_id  BIGINT    NOT NULL,
	book_id  BIGINT    NOT NULL,
	added_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
	PRIMARY KEY (list_id, book_id),
	FOREIGN KEY (list_id) REFERENCES reading_lists (id) ON DELETE CASCADE,
	FOREIGN KEY (book_id) REFERENCES books (id)
);

INSERT INTO reading_lists (reader_id, name, is_default) SELECT id, 'Want to read', TRUE FROM readers;
