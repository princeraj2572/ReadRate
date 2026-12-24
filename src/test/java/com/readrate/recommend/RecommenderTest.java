package com.readrate.recommend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.time.LocalDate;

import com.readrate.IntegrationTest;
import com.readrate.account.ReaderService;
import com.readrate.list.ListService;
import com.readrate.reading.ReadingService;
import com.readrate.review.ReviewService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RecommenderTest extends IntegrationTest {

	private static final long DUNE = 25;
	private static final long FOUNDATION = 31;
	private static final long NEUROMANCER = 29;
	private static final long BEACH_READ = 66;

	@Autowired
	private Recommender recommender;

	@Autowired
	private ReviewService reviews;

	@Autowired
	private ReadingService readings;

	@Autowired
	private ListService lists;

	@Autowired
	private ReaderService readers;

	private long ana;

	@BeforeEach
	void setUp() {
		ana = readers.create("ana", "correct horse");
		for (var name : new String[] { "ben", "cy", "dee" }) {
			var id = readers.create(name, "correct horse");
			reviews.save(id, DUNE, 5, null);
			reviews.save(id, FOUNDATION, 5, null);
			reviews.save(id, BEACH_READ, 1, null);
		}
	}

	@Test
	void picksComeFromReadersWithTheSameTaste() {
		reviews.save(ana, DUNE, 5, null);
		assertThat(recommender.picks(ana, 5).get(0)).satisfies(pick -> {
			assertThat(pick.book().id()).isEqualTo(FOUNDATION);
			assertThat(pick.reason()).isEqualTo("Readers who liked Dune liked this too");
		});
	}

	@Test
	void genresTheReaderRatesHighlyComeFirst() {
		reviews.save(ana, NEUROMANCER, 5, null);
		var picks = recommender.picks(ana, 100);
		assertThat(picks.stream().limit(5)).allSatisfy(pick -> assertThat(pick.book().genre()).isIn("science-fiction", "classics", "fiction"));
		assertThat(picks.get(1).reason()).isEqualTo("You rate science fiction highly");
		assertThat(picks.get(picks.size() - 1).book().id()).isEqualTo(BEACH_READ);
	}

	@Test
	void booksTheReaderAlreadyKnowsAreLeftOut() {
		reviews.save(ana, DUNE, 5, null);
		readings.finish(ana, FOUNDATION, LocalDate.now());
		lists.add(ana, lists.of(ana).get(0).id(), NEUROMANCER);
		assertThat(recommender.picks(ana, 200)).extracting(p -> p.book().id()).isNotEmpty().doesNotContain(DUNE, FOUNDATION, NEUROMANCER);
	}

	@Test
	void newReadersGetWellRatedBooks() throws Exception {
		assertThat(recommender.picks(ana, 3)).hasSize(3).allSatisfy(pick -> assertThat(pick.reason()).isEqualTo("Well rated by other readers"));
		mvc.perform(get("/for-you").with(user(readers.loadUserByUsername("ana")))).andExpect(content().string(containsString("Rate a few books")));
		mvc.perform(get("/for-you")).andExpect(redirectedUrl("/login"));
	}
}
