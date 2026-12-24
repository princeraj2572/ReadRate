CREATE TABLE genres (
	id   BIGINT PRIMARY KEY,
	slug VARCHAR(30) NOT NULL UNIQUE,
	name VARCHAR(40) NOT NULL
);

INSERT INTO genres (id, slug, name) VALUES
	(1, 'fiction', 'Fiction'),
	(2, 'classics', 'Classics'),
	(3, 'science-fiction', 'Science fiction'),
	(4, 'fantasy', 'Fantasy'),
	(5, 'mystery', 'Mystery'),
	(6, 'thriller', 'Thriller'),
	(7, 'romance', 'Romance'),
	(8, 'history', 'History'),
	(9, 'memoir', 'Memoir'),
	(10, 'science', 'Science & ideas');

CREATE TABLE books (
	id             BIGINT PRIMARY KEY AUTO_INCREMENT,
	title          VARCHAR(200) NOT NULL,
	author         VARCHAR(120) NOT NULL,
	published_year SMALLINT,
	pages          INT,
	description    VARCHAR(1000),
	cover_id       BIGINT, -- Open Library cover
	rating_count   INT NOT NULL DEFAULT 0,
	rating_sum     INT NOT NULL DEFAULT 0,
	-- Every book starts with ten votes of 3.5, so a single 5-star rating cannot top the rankings.
	score          DECIMAL(4, 3) GENERATED ALWAYS AS ((rating_sum + 35) / (rating_count + 10)) STORED,
	created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
	UNIQUE KEY one_book_per_author_and_title (title, author),
	KEY by_score (score)
);

-- Position 0 is the main genre: it decides the colour of the book.
CREATE TABLE book_genres (
	book_id  BIGINT  NOT NULL,
	position TINYINT NOT NULL,
	genre_id BIGINT  NOT NULL,
	PRIMARY KEY (book_id, position),
	UNIQUE KEY by_genre (genre_id, book_id),
	FOREIGN KEY (book_id) REFERENCES books (id) ON DELETE CASCADE,
	FOREIGN KEY (genre_id) REFERENCES genres (id)
);
