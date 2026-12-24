package com.readrate.recommend;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.readrate.book.Book;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Finds unread books for a reader. Three things count: how often readers who liked the same books also liked this one, how the reader
 * rates its genres, and its score.
 */
@Service
public class Recommender {

	/** {@code both} readers liked the two books; {@code likes} readers liked each of them. */
	record Link(long likedId, String likedTitle, long bookId, int both, int likedLikes, int bookLikes) {

		/** From 0 to 1. Books that everybody likes do not win just because they are everywhere. */
		double strength() {
			return both / Math.sqrt((double) likedLikes * bookLikes);
		}
	}

	record Taste(long bookId, String genre, double weight) {
	}

	private static final int CANDIDATES = 300;

	/** A book the reader has rated, read, is reading, or already plans to read. */
	private static final String KNOWN = """
			SELECT book_id FROM reviews WHERE reader_id = :me
			UNION SELECT book_id FROM readings WHERE reader_id = :me
			UNION SELECT lb.book_id FROM list_books lb JOIN reading_lists l ON l.id = lb.list_id WHERE l.reader_id = :me AND l.is_default
			""";

	private final JdbcClient db;

	Recommender(JdbcClient db) {
		this.db = db;
	}

	public boolean knows(long readerId) {
		return db.sql("SELECT EXISTS (SELECT 1 FROM reviews WHERE reader_id = ?)").param(readerId).query(Boolean.class).single();
	}

	public List<Pick> picks(long readerId, int size) {
		var links = links(readerId);
		var tastes = tastes(readerId);
		var linked = links.stream().map(Link::bookId).distinct().toList();
		var candidates = db.sql(Book.SELECT + "WHERE b.id NOT IN (" + KNOWN + ") ORDER BY b.id IN (:linked) DESC, b.score DESC, b.id LIMIT :size")
				.param("me", readerId)
				.param("linked", linked.isEmpty() ? List.of(-1L) : linked)
				.param("size", CANDIDATES)
				.query(Book.class)
				.list();
		return rank(candidates, links, tastes).stream().limit(size).toList();
	}

	static List<Pick> rank(List<Book> candidates, List<Link> links, List<Taste> tastes) {
		var similarity = new HashMap<Long, Double>();
		var closest = new HashMap<Long, Link>();
		for (var link : links) {
			similarity.merge(link.bookId(), link.strength(), Double::sum);
			closest.merge(link.bookId(), link, (a, b) -> a.strength() >= b.strength() ? a : b);
		}
		var taste = new HashMap<Long, Taste>();
		tastes.forEach(t -> taste.merge(t.bookId(), t, (a, b) -> a.weight() >= b.weight() ? a : b));

		Map<Long, Double> points = new HashMap<>();
		for (var book : candidates) {
			var genre = taste.get(book.id());
			points.put(book.id(), similarity.getOrDefault(book.id(), 0.0) + (genre == null ? 0 : genre.weight() / 2) + (book.score() - 3.5));
		}
		return candidates.stream()
				.sorted(Comparator.comparingDouble((Book b) -> points.get(b.id())).reversed())
				.map(b -> new Pick(b, reason(closest.get(b.id()), taste.get(b.id()))))
				.toList();
	}

	private static String reason(Link link, Taste taste) {
		if (link != null) {
			return "Readers who liked " + link.likedTitle() + " liked this too";
		}
		return taste != null && taste.weight() > 0 ? "You rate " + taste.genre().toLowerCase() + " highly" : "Well rated by other readers";
	}

	// shortcut: only the 30 books liked last are compared, and on every visit. Store the links nightly once ratings reach the millions.
	private List<Link> links(long readerId) {
		return db.sql("""
				WITH liked AS (
					SELECT r.book_id, b.title FROM reviews r JOIN books b ON b.id = r.book_id
					WHERE r.reader_id = :me AND r.rating >= 4 ORDER BY r.updated_at DESC, r.id DESC LIMIT 30
				), pairs AS (
					SELECT liked.book_id AS liked_id, liked.title AS liked_title, other.book_id, COUNT(*) AS `both`
					FROM liked
					JOIN reviews same ON same.book_id = liked.book_id AND same.rating >= 4 AND same.reader_id <> :me
					JOIN reviews other ON other.reader_id = same.reader_id AND other.rating >= 4
					WHERE other.book_id NOT IN (%s)
					GROUP BY liked.book_id, liked.title, other.book_id
				), likes AS (
					SELECT book_id, COUNT(*) AS n FROM reviews
					WHERE rating >= 4 AND book_id IN (SELECT liked_id FROM pairs UNION SELECT book_id FROM pairs)
					GROUP BY book_id
				)
				SELECT p.liked_id, p.liked_title, p.book_id, p.`both`, a.n AS liked_likes, b.n AS book_likes
				FROM pairs p JOIN likes a ON a.book_id = p.liked_id JOIN likes b ON b.book_id = p.book_id
				""".formatted(KNOWN)).param("me", readerId).query(Link.class).list();
	}

	/** How far from 3 stars the reader rates each genre of each book on average, pulled towards zero while there are few ratings. */
	private List<Taste> tastes(long readerId) {
		return db.sql("""
				WITH taste AS (
					SELECT bg.genre_id, SUM(r.rating - 3) / (COUNT(*) + 2) AS weight
					FROM reviews r JOIN book_genres bg ON bg.book_id = r.book_id
					WHERE r.reader_id = :me GROUP BY bg.genre_id
				)
				SELECT bg.book_id, g.name AS genre, taste.weight
				FROM taste JOIN genres g ON g.id = taste.genre_id JOIN book_genres bg ON bg.genre_id = taste.genre_id
				""").param("me", readerId).query(Taste.class).list();
	}
}
