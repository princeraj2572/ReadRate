package com.readrate.reading;

import java.time.LocalDate;
import java.util.List;

import com.readrate.book.BookRepository;
import com.readrate.list.ListService;
import com.readrate.web.NotFoundException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReadingService {

	/** The dates do not make sense. The message is for the reader. */
	public static class InvalidDatesException extends RuntimeException {

		InvalidDatesException(String message) {
			super(message);
		}
	}

	private static final String SELECT = """
			SELECT h.id, h.book_id, b.title, b.author, b.pages, b.cover_id, g.slug AS genre, h.started_on, h.finished_on, r.rating
			FROM readings h
			JOIN books b ON b.id = h.book_id
			JOIN book_genres main ON main.book_id = b.id AND main.position = 0
			JOIN genres g ON g.id = main.genre_id
			LEFT JOIN reviews r ON r.book_id = h.book_id AND r.reader_id = h.reader_id
			WHERE h.reader_id = ?
			""";

	private final JdbcClient db;
	private final BookRepository books;
	private final ListService lists;

	ReadingService(JdbcClient db, BookRepository books, ListService lists) {
		this.db = db;
		this.books = books;
		this.lists = lists;
	}

	/** Does nothing when the reader is already reading this book. */
	@Transactional
	public void start(long readerId, long bookId) {
		books.get(bookId);
		db.sql("INSERT INTO readings (reader_id, book_id, started_on) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE id = id")
				.params(readerId, bookId, LocalDate.now())
				.update();
		lists.removeFromWantToRead(readerId, bookId);
	}

	/** Closes the open reading of this book, or records a finished one when there is none. */
	@Transactional
	public void finish(long readerId, long bookId, LocalDate finishedOn) {
		books.get(bookId);
		var startedOn = ofBook(readerId, bookId).stream().filter(r -> r.finishedOn() == null).map(Reading::startedOn).findFirst();
		check(startedOn.orElse(null), finishedOn);
		var closed = db.sql("UPDATE readings SET finished_on = ? WHERE reader_id = ? AND book_id = ? AND is_open = 1")
				.params(finishedOn, readerId, bookId)
				.update();
		if (closed == 0) {
			db.sql("INSERT INTO readings (reader_id, book_id, finished_on) VALUES (?, ?, ?)").params(readerId, bookId, finishedOn).update();
		}
		lists.removeFromWantToRead(readerId, bookId);
	}

	@Transactional
	public void changeDates(long readerId, long id, LocalDate startedOn, LocalDate finishedOn) {
		check(startedOn, finishedOn);
		var found = db.sql("SELECT id FROM readings WHERE id = ? AND reader_id = ? FOR UPDATE").params(id, readerId).query(Long.class).optional();
		if (found.isEmpty()) {
			throw new NotFoundException();
		}
		try {
			db.sql("UPDATE readings SET started_on = ?, finished_on = ? WHERE id = ?").params(startedOn, finishedOn, id).update();
		}
		catch (DuplicateKeyException e) {
			throw new InvalidDatesException("You are already reading this book. Finish that one first.");
		}
	}

	public void delete(long readerId, long id) {
		if (db.sql("DELETE FROM readings WHERE id = ? AND reader_id = ?").params(id, readerId).update() == 0) {
			throw new NotFoundException();
		}
	}

	public List<Reading> open(long readerId) {
		return db.sql(SELECT + "AND h.is_open = 1 ORDER BY h.started_on DESC, h.id DESC").param(readerId).query(Reading.class).list();
	}

	public List<Reading> ofBook(long readerId, long bookId) {
		return db.sql(SELECT + "AND h.book_id = ? ORDER BY h.is_open DESC, h.finished_on DESC, h.id DESC")
				.params(readerId, bookId)
				.query(Reading.class)
				.list();
	}

	public ReadingYear year(long readerId, int year) {
		return new ReadingYear(year, db.sql(SELECT + "AND h.finished_on BETWEEN ? AND ? ORDER BY h.finished_on, h.id")
				.params(readerId, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))
				.query(Reading.class)
				.list());
	}

	/** The years with a finished book, newest first. */
	public List<Integer> years(long readerId) {
		return db.sql("SELECT DISTINCT YEAR(finished_on) AS y FROM readings WHERE reader_id = ? AND finished_on IS NOT NULL ORDER BY y DESC")
				.param(readerId)
				.query(Integer.class)
				.list();
	}

	private static void check(LocalDate startedOn, LocalDate finishedOn) {
		// For readers whose day starts before the server's, tomorrow is already today.
		var latest = LocalDate.now().plusDays(1);
		if ((startedOn != null && startedOn.isAfter(latest)) || (finishedOn != null && finishedOn.isAfter(latest))) {
			throw new InvalidDatesException("That date is in the future.");
		}
		if (startedOn != null && finishedOn != null && finishedOn.isBefore(startedOn)) {
			throw new InvalidDatesException("The finish date is before the start date.");
		}
	}
}
