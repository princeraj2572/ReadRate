package com.readrate.review;

import java.util.List;
import java.util.Optional;

import com.readrate.web.NotFoundException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The only place that changes reviews, because each change also updates the totals stored on the book. */
@Service
public class ReviewService {

	private static final String SELECT = """
			SELECT r.book_id, b.title AS book_title, u.username, r.rating, r.body, r.updated_at
			FROM reviews r JOIN readers u ON u.id = r.reader_id JOIN books b ON b.id = r.book_id
			""";

	private final JdbcClient db;

	ReviewService(JdbcClient db) {
		this.db = db;
	}

	@Transactional
	public void save(long readerId, long bookId, int rating, String body) {
		lock(bookId);
		db.sql("""
				INSERT INTO reviews (reader_id, book_id, rating, body) VALUES (?, ?, ?, ?) AS new
				ON DUPLICATE KEY UPDATE rating = new.rating, body = new.body, updated_at = CURRENT_TIMESTAMP
				""").params(readerId, bookId, rating, body).update();
		updateTotals(bookId);
	}

	@Transactional
	public void delete(long readerId, long bookId) {
		lock(bookId);
		db.sql("DELETE FROM reviews WHERE reader_id = ? AND book_id = ?").params(readerId, bookId).update();
		updateTotals(bookId);
	}

	/** Ratings of the same book wait for each other here. Without this they could deadlock in updateTotals. */
	private void lock(long bookId) {
		db.sql("SELECT id FROM books WHERE id = ? FOR UPDATE").param(bookId).query(Long.class).optional().orElseThrow(NotFoundException::new);
	}

	private void updateTotals(long bookId) {
		db.sql("""
				UPDATE books SET
					rating_count = (SELECT COUNT(*) FROM reviews WHERE book_id = :id),
					rating_sum = (SELECT COALESCE(SUM(rating), 0) FROM reviews WHERE book_id = :id)
				WHERE id = :id
				""").param("id", bookId).update();
	}

	public Optional<Review> find(long readerId, long bookId) {
		return db.sql(SELECT + "WHERE r.reader_id = ? AND r.book_id = ?").params(readerId, bookId).query(Review.class).optional();
	}

	/** The newest reviews that have a text. */
	public List<Review> ofBook(long bookId) {
		return db.sql(SELECT + "WHERE r.book_id = ? AND r.body IS NOT NULL ORDER BY r.updated_at DESC, r.id DESC LIMIT 50")
				.param(bookId)
				.query(Review.class)
				.list();
	}

	/** The newest reviews on the whole site that have a text. */
	public List<Review> latest(int size) {
		return db.sql(SELECT + "WHERE r.body IS NOT NULL ORDER BY r.updated_at DESC, r.id DESC LIMIT ?").param(size).query(Review.class).list();
	}

	/** How many readers gave 1, 2, 3, 4 and 5 stars, in that order. */
	public int[] spread(long bookId) {
		var counts = new int[5];
		db.sql("SELECT rating, COUNT(*) FROM reviews WHERE book_id = ? GROUP BY rating").param(bookId)
				.query(row -> {
					counts[row.getInt(1) - 1] = row.getInt(2);
				});
		return counts;
	}
}
