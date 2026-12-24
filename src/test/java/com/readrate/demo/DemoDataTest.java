package com.readrate.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.readrate.IntegrationTest;
import com.readrate.account.ReaderService;
import com.readrate.book.BookRepository;
import com.readrate.list.ListService;
import com.readrate.reading.ReadingService;
import com.readrate.recommend.Recommender;
import com.readrate.review.ReviewService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

class DemoDataTest extends IntegrationTest {

	@Autowired
	private ApplicationContext context;

	@Autowired
	private ReaderService readers;

	@Autowired
	private ReviewService reviews;

	@Autowired
	private ReadingService readings;

	@Autowired
	private ListService lists;

	@Autowired
	private BookRepository books;

	@Autowired
	private Recommender recommender;

	@Test
	void sampleDataStaysOutOfRealSites() {
		assertThat(context.getBeansOfType(DemoData.class)).isEmpty();
	}

	@Test
	void theDemoFillsEveryPageOnce() {
		var demo = new DemoData(db, readers, reviews, readings, lists);
		demo.afterSingletonsInstantiated();
		demo.afterSingletonsInstantiated();

		var me = readers.loadUserByUsername(DemoData.USERNAME).id();
		assertThat(readings.open(me)).hasSize(2);
		assertThat(lists.of(me)).hasSize(3);
		assertThat(recommender.picks(me, 6)).hasSize(6).anySatisfy(pick -> assertThat(pick.reason()).startsWith("Readers who liked"));
		assertThat(books.genres()).allSatisfy(genre -> assertThat(books.ranked(genre.slug(), 50)).hasSizeGreaterThan(5));
	}
}
