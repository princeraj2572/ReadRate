package com.readrate.book;

import java.util.List;

import com.readrate.web.NotFoundException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class BookRepository {

	static final int PAGE_SIZE = 24;

	public record Results(List<Book> books, long total) {

		public long pages() {
			return Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		}
	}

	private final JdbcClient db;

	BookRepository(JdbcClient db) {
		this.db = db;
	}

	// shortcut: LIKE reads every book, add a FULLTEXT index when the catalogue passes about 50,000 books
	public Results search(String q, String genre, Sort sort, int page) {
		var where = """
				WHERE (:q IS NULL OR b.title LIKE :q OR b.author LIKE :q)
				  AND (:genre IS NULL OR EXISTS (
				       SELECT 1 FROM book_genres x JOIN genres xg ON xg.id = x.genre_id WHERE x.book_id = b.id AND xg.slug = :genre))
				""";
		var like = q == null || q.isBlank() ? null : "%" + q.strip().replaceAll("[\\\\%_]", "\\\\$0") + "%";
		var slug = genre == null || genre.isBlank() ? null : genre;
		var books = db.sql(Book.SELECT + where + "ORDER BY " + sort.sql + " LIMIT :size OFFSET :offset")
				.param("q", like)
				.param("genre", slug)
				.param("size", PAGE_SIZE)
				.param("offset", (page - 1L) * PAGE_SIZE)
				.query(Book.class)
				.list();
		var total = db.sql("SELECT COUNT(*) FROM books b " + where).param("q", like).param("genre", slug).query(Long.class).single();
		return new Results(books, total);
	}

	public Book get(long id) {
		return db.sql(Book.SELECT + "WHERE b.id = ?").param(id).query(Book.class).optional().orElseThrow(NotFoundException::new);
	}

	/** The best rated books, in one genre or (with null) in all of them. Books without a rating are left out. */
	public List<Book> ranked(String genre, int size) {
		return db.sql(Book.SELECT + """
				WHERE b.rating_count > 0 AND (:genre IS NULL OR EXISTS (
				      SELECT 1 FROM book_genres x JOIN genres xg ON xg.id = x.genre_id WHERE x.book_id = b.id AND xg.slug = :genre))
				ORDER BY b.score DESC, b.rating_count DESC, b.id LIMIT :size
				""").param("genre", genre).param("size", size).query(Book.class).list();
	}

	/** Like ranked, but filled up with unrated books. */
	public List<Book> best(int size) {
		return db.sql(Book.SELECT + "ORDER BY b.rating_count > 0 DESC, b.score DESC, b.id LIMIT ?").param(size).query(Book.class).list();
	}

	public List<Genre> genres() {
		return db.sql("SELECT slug, name FROM genres ORDER BY id").query(Genre.class).list();
	}

	public List<Genre> genresOf(long bookId) {
		return db.sql("SELECT g.slug, g.name FROM book_genres bg JOIN genres g ON g.id = bg.genre_id WHERE bg.book_id = ? ORDER BY bg.position")
				.param(bookId)
				.query(Genre.class)
				.list();
	}

	/** Throws DuplicateKeyException when the same author already has a book with this title. */
	@Transactional
	public long add(String title, String author, Integer year, Integer pages, String description, String genre) {
		var key = new GeneratedKeyHolder();
		db.sql("INSERT INTO books (title, author, published_year, pages, description) VALUES (?, ?, ?, ?, ?)")
				.params(title, author, year, pages, description)
				.update(key);
		var id = key.getKey().longValue();
		db.sql("INSERT INTO book_genres (book_id, position, genre_id) SELECT ?, 0, id FROM genres WHERE slug = ?")
				.params(id, genre)
				.update();
		return id;
	}
}
