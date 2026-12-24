package com.readrate.book;

/** {@code genre} is the slug of the main genre, which gives the book its colour. */
public record Book(long id, String title, String author, Integer publishedYear, Integer pages, String description, Long coverId,
		int ratingCount, int ratingSum, double score, String genre) {

	/** Join this with a WHERE or ORDER BY. Use {@code b} for the book. */
	public static final String SELECT = """
			SELECT b.id, b.title, b.author, b.published_year, b.pages, b.description, b.cover_id,
			       b.rating_count, b.rating_sum, b.score, g.slug AS genre
			FROM books b
			JOIN book_genres main ON main.book_id = b.id AND main.position = 0
			JOIN genres g ON g.id = main.genre_id
			""";

	public double average() {
		return ratingCount == 0 ? 0 : (double) ratingSum / ratingCount;
	}

	public int spineWidth() {
		return Spine.width(pages);
	}

	public int spineHeight() {
		return Spine.height(ratingCount == 0 ? null : average());
	}
}
