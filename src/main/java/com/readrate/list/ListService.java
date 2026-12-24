package com.readrate.list;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.readrate.book.Book;
import com.readrate.book.BookRepository;
import com.readrate.web.NotFoundException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ListService {

	private static final String SELECT = """
			SELECT l.id, l.reader_id, u.username, l.name, l.is_public, l.is_default,
			       (SELECT COUNT(*) FROM list_books lb WHERE lb.list_id = l.id) AS size
			FROM reading_lists l JOIN readers u ON u.id = l.reader_id
			""";

	private final JdbcClient db;
	private final BookRepository books;

	ListService(JdbcClient db, BookRepository books) {
		this.db = db;
		this.books = books;
	}

	public List<ReadingList> of(long readerId) {
		return db.sql(SELECT + "WHERE l.reader_id = ? ORDER BY l.is_default DESC, l.name").param(readerId).query(ReadingList.class).list();
	}

	/** A list the reader may look at: a public one, or their own. Pass null for a visitor without an account. */
	public ReadingList visible(Long readerId, long id) {
		return db.sql(SELECT + "WHERE l.id = ? AND (l.is_public OR l.reader_id = ?)").params(id, readerId)
				.query(ReadingList.class)
				.optional()
				.orElseThrow(NotFoundException::new);
	}

	private ReadingList own(long readerId, long id) {
		return db.sql(SELECT + "WHERE l.id = ? AND l.reader_id = ?").params(id, readerId)
				.query(ReadingList.class)
				.optional()
				.orElseThrow(NotFoundException::new);
	}

	public List<Book> books(long id) {
		return db.sql(Book.SELECT + "JOIN list_books lb ON lb.book_id = b.id WHERE lb.list_id = ? ORDER BY lb.added_at DESC, b.title")
				.param(id)
				.query(Book.class)
				.list();
	}

	/** The reader's lists that hold this book. */
	public Set<Long> holding(long readerId, long bookId) {
		return new HashSet<>(db.sql("SELECT l.id FROM reading_lists l JOIN list_books lb ON lb.list_id = l.id WHERE l.reader_id = ? AND lb.book_id = ?")
				.params(readerId, bookId)
				.query(Long.class)
				.list());
	}

	/** Throws DuplicateKeyException when the reader already has a list with this name. */
	public long create(long readerId, String name) {
		var key = new GeneratedKeyHolder();
		db.sql("INSERT INTO reading_lists (reader_id, name) VALUES (?, ?)").params(readerId, name).update(key);
		return key.getKey().longValue();
	}

	/** Throws DuplicateKeyException when the reader already has another list with this name. */
	@Transactional
	public void change(long readerId, long id, String name, boolean isPublic) {
		var list = own(readerId, id);
		db.sql("UPDATE reading_lists SET name = ?, is_public = ? WHERE id = ?")
				.params(list.isDefault() ? list.name() : name, isPublic, id)
				.update();
	}

	@Transactional
	public void delete(long readerId, long id) {
		if (own(readerId, id).isDefault()) {
			throw new NotFoundException();
		}
		db.sql("DELETE FROM reading_lists WHERE id = ?").param(id).update();
	}

	@Transactional
	public void add(long readerId, long id, long bookId) {
		own(readerId, id);
		books.get(bookId);
		db.sql("INSERT INTO list_books (list_id, book_id) VALUES (?, ?) ON DUPLICATE KEY UPDATE book_id = book_id").params(id, bookId).update();
	}

	@Transactional
	public void remove(long readerId, long id, long bookId) {
		own(readerId, id);
		db.sql("DELETE FROM list_books WHERE list_id = ? AND book_id = ?").params(id, bookId).update();
	}

	/** Once a reader starts or finishes a book, it is no longer something they want to read. */
	public void removeFromWantToRead(long readerId, long bookId) {
		db.sql("""
				DELETE lb FROM list_books lb JOIN reading_lists l ON l.id = lb.list_id
				WHERE l.reader_id = ? AND l.is_default AND lb.book_id = ?
				""").params(readerId, bookId).update();
	}
}
