package com.readrate.demo;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import com.readrate.account.ReaderService;
import com.readrate.list.ListService;
import com.readrate.reading.ReadingService;
import com.readrate.review.ReviewService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sample readers, ratings and reviews, to show what the site looks like in use. They are made up, so this runs only with the "demo"
 * profile and only on an empty database. Never use the profile on a real site: the password of the demo account is public.
 */
@Component
@Profile("demo")
class DemoData implements SmartInitializingSingleton {

	static final String USERNAME = "demo";
	static final String PASSWORD = "demo-reader";

	private static final Logger log = LoggerFactory.getLogger(DemoData.class);

	private static final int READERS = 60;

	private static final List<String> GENRES = List.of("fiction", "classics", "science-fiction", "fantasy", "mystery", "thriller", "romance",
			"history", "memoir", "science");

	private record Sample(String title, int rating, String body) {
	}

	private static final List<Sample> REVIEWS = List.of(
			new Sample("Dune", 5, "The politics take a while to click. Once they do, every dinner scene feels as tense as a battle."),
			new Sample("Dune", 3, "Brilliant world, chilly people. I admired it more than I enjoyed it."),
			new Sample("Project Hail Mary", 5, "I missed my stop twice. The friendship at the centre of this is the best thing Weir has written."),
			new Sample("Piranesi", 5, "Short, strange and very kind. Go in knowing nothing."),
			new Sample("Circe", 4, "Slow in the middle, but her voice carries it. The last fifty pages are perfect."),
			new Sample("Rebecca", 5, "A whole novel about a woman who isn't in it. The house is the scariest character."),
			new Sample("Gone Girl", 4, "I changed sides three times and ended up trusting nobody."),
			new Sample("Pachinko", 5, "Four generations and I could tell every one of them apart. Keep the family tree handy anyway."),
			new Sample("Educated", 4, "Hard to read in places. What stayed with me is how fair she tries to be."),
			new Sample("Atomic Habits", 3, "Useful ideas that would fit in a long article. The chapter on environment is worth it."),
			new Sample("The Hobbit", 5, "Read it aloud to my niece. We both did the voices."),
			new Sample("Normal People", 2, "I wanted to shut them in a room until they finished one conversation."),
			new Sample("The Name of the Rose", 4, "Skip nothing, even the Latin. The library alone is worth the climb."),
			new Sample("Born a Crime", 5, "Get the audiobook if you can. Funny on every page and then suddenly not."));

	private final JdbcClient db;
	private final ReaderService readers;
	private final ReviewService reviews;
	private final ReadingService readings;
	private final ListService lists;

	DemoData(JdbcClient db, ReaderService readers, ReviewService reviews, ReadingService readings, ListService lists) {
		this.db = db;
		this.readers = readers;
		this.reviews = reviews;
		this.readings = readings;
		this.lists = lists;
	}

	/** Runs before the site opens, so nobody sees it half filled. */
	@Override
	@Transactional
	public void afterSingletonsInstantiated() {
		if (db.sql("SELECT EXISTS (SELECT 1 FROM readers)").query(Boolean.class).single()) {
			return;
		}
		// The same seed gives the same site every time.
		var random = new Random(7);
		var genresOf = new HashMap<Long, List<String>>();
		db.sql("SELECT bg.book_id, g.slug FROM book_genres bg JOIN genres g ON g.id = bg.genre_id ORDER BY bg.book_id, bg.position")
				.query(row -> {
					genresOf.computeIfAbsent(row.getLong(1), id -> new ArrayList<>()).add(row.getString(2));
				});
		var idOf = new HashMap<String, Long>();
		db.sql("SELECT id, title FROM books").query(row -> {
			idOf.put(row.getString(2), row.getLong(1));
		});
		var quality = new HashMap<Long, Double>();
		genresOf.keySet().forEach(book -> quality.put(book, 3.4 + random.nextGaussian() * 0.45));

		for (int i = 1; i <= READERS; i++) {
			// Nobody signs in as these readers, so they get a random password that is never shown.
			db.sql("INSERT INTO readers (username, password_hash) VALUES (?, ?)").params("sample_reader_" + i, "{noop}" + UUID.randomUUID()).update();
		}
		var ids = db.sql("SELECT id FROM readers ORDER BY id").query(Long.class).list();
		var ratings = new ArrayList<String>();
		for (int i = 0; i < ids.size(); i++) {
			rateLikeAPerson(ids.get(i), GENRES.get(i % GENRES.size()), GENRES.get(random.nextInt(GENRES.size())), genresOf, quality, random, ratings);
		}
		// One statement for all of them: through ReviewService this takes many seconds.
		db.sql("INSERT INTO reviews (reader_id, book_id, rating) VALUES " + String.join(", ", ratings)).update();
		db.sql("""
				UPDATE books b JOIN (SELECT book_id, COUNT(*) AS n, SUM(rating) AS total FROM reviews GROUP BY book_id) r ON r.book_id = b.id
				SET b.rating_count = r.n, b.rating_sum = r.total
				""").update();
		for (int i = 0; i < REVIEWS.size(); i++) {
			var sample = REVIEWS.get(i);
			reviews.save(ids.get(i * 4), idOf.get(sample.title()), sample.rating(), sample.body());
		}
		// Spread the reviews over the last months, so "latest" means something.
		db.sql("UPDATE reviews SET updated_at = updated_at - INTERVAL (id * 37 MOD 4000) HOUR").update();

		addDemoReader(idOf);
		log.info("Added sample data. Sign in as \"{}\" with the password \"{}\".", USERNAME, PASSWORD);
	}

	/** Everyone has two favourite genres, reads mostly those, and rates them higher. */
	private void rateLikeAPerson(long reader, String favourite, String second, Map<Long, List<String>> genresOf, Map<Long, Double> quality,
			Random random, List<String> ratings) {
		genresOf.forEach((book, genres) -> {
			double liking = genres.contains(favourite) ? 0.9 : genres.contains(second) ? 0.5 : -0.3;
			if (random.nextDouble() < 0.28 + liking * 0.4) {
				var rating = Math.round(quality.get(book) + liking + random.nextGaussian() * 0.7);
				ratings.add("(%d, %d, %d)".formatted(reader, book, Math.max(1, Math.min(5, rating))));
			}
		});
	}

	private void addDemoReader(Map<String, Long> idOf) {
		var me = readers.create(USERNAME, PASSWORD);
		var titles = List.of("The Hobbit", "Project Hail Mary", "Normal People", "SPQR", "The Martian", "Circe", "Animal Farm",
				"The Left Hand of Darkness", "Gone Girl", "A Game of Thrones", "Educated", "The Song of Achilles", "Sapiens",
				"Murder on the Orient Express", "Station Eleven", "The Way of Kings", "Persepolis", "Neuromancer");
		var ratings = new int[] { 5, 5, 3, 4, 4, 5, 4, 5, 3, 4, 4, 5, 3, 4, 5, 0, 4, 4 };
		var today = LocalDate.now();
		// Finished books are spread over the last eighteen months, whatever the date is today.
		for (int i = 0; i < titles.size(); i++) {
			var book = idOf.get(titles.get(i));
			readings.finish(me, book, today.minusDays(4 + i * 30L - (i % 3) * 9L));
			if (ratings[i] > 0) {
				reviews.save(me, book, ratings[i], null);
			}
		}
		readings.start(me, idOf.get("Piranesi"));
		readings.start(me, idOf.get("The Silk Roads"));
		var open = readings.open(me);
		for (int i = 0; i < open.size(); i++) {
			readings.changeDates(me, open.get(i).id(), today.minusDays(5 + i * 16L), null);
		}

		var wantToRead = lists.of(me).get(0).id();
		for (var title : List.of("Wolf Hall", "Foundation", "Rebecca", "Cosmos", "The Name of the Rose")) {
			lists.add(me, wantToRead, idOf.get(title));
		}
		var journeys = lists.create(me, "Long journeys");
		lists.change(me, journeys, "Long journeys", true);
		for (var title : List.of("The Fellowship of the Ring", "Dune", "Life of Pi", "The Count of Monte Cristo", "The Hobbit", "Station Eleven")) {
			lists.add(me, journeys, idOf.get(title));
		}
		var weekend = lists.create(me, "Short enough for a weekend");
		for (var title : List.of("The Stranger", "Animal Farm", "Piranesi", "Persepolis", "Man's Search for Meaning", "The Great Gatsby")) {
			lists.add(me, weekend, idOf.get(title));
		}
	}
}
