package com.readrate.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.readrate.IntegrationTest;
import com.readrate.account.Reader;
import com.readrate.account.ReaderService;
import com.readrate.book.BookRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

class ReviewTest extends IntegrationTest {

	private static final long DUNE = 25;

	@Autowired
	private ReviewService reviews;

	@Autowired
	private ReaderService readers;

	@Autowired
	private BookRepository books;

	private Reader reader(String name) {
		readers.create(name, "correct horse");
		return readers.loadUserByUsername(name);
	}

	private ResultActions rate(Reader reader, String rating, String body) throws Exception {
		return mvc.perform(post("/books/{id}/review", DUNE).with(user(reader)).with(csrf()).param("rating", rating).param("body", body));
	}

	@Test
	void ratingsChangeTheTotalsOfTheBook() throws Exception {
		var ana = reader("ana");
		rate(ana, "5", "").andExpect(redirectedUrl("/books/25"));
		rate(reader("ben"), "2", "");
		assertThat(books.get(DUNE)).satisfies(b -> {
			assertThat(b.ratingCount()).isEqualTo(2);
			assertThat(b.average()).isEqualTo(3.5);
			assertThat(b.score()).isEqualTo(3.5);
		});

		rate(ana, "4", "");
		assertThat(books.get(DUNE).ratingSum()).isEqualTo(6);
		assertThat(reviews.spread(DUNE)).containsExactly(0, 1, 0, 1, 0);

		mvc.perform(post("/books/{id}/review/delete", DUNE).with(user(ana)).with(csrf())).andExpect(redirectedUrl("/books/25"));
		assertThat(books.get(DUNE).ratingCount()).isEqualTo(1);
	}

	@Test
	void onlyTheReaderWhoJustRatedSeesTheStroke() throws Exception {
		rate(reader("ana"), "5", "").andExpect(flash().attribute("rated", true));
		mvc.perform(get("/books/{id}", DUNE).flashAttr("rated", true)).andExpect(content().string(containsString("just-rated")));
		mvc.perform(get("/books/{id}", DUNE)).andExpect(status().isOk()).andExpect(content().string(not(containsString("just-rated"))));
	}

	@Test
	void reviewsAreShownAsPlainText() throws Exception {
		rate(reader("ana"), "5", "<img src=x onerror=alert(1)> Loved it");
		mvc.perform(get("/books/{id}", DUNE))
				.andExpect(content().string(containsString("Loved it")))
				.andExpect(content().string(containsString("&lt;img src=x")))
				.andExpect(content().string(not(containsString("<img src=x"))));
	}

	@Test
	void onlyWholeStarsFromOneToFiveAreAccepted() throws Exception {
		var ana = reader("ana");
		for (var rating : new String[] { "0", "6", "-1", "4.5", "" }) {
			rate(ana, rating, "").andExpect(status().isBadRequest());
		}
		rate(ana, "3", "a".repeat(5001)).andExpect(status().isBadRequest());
		rate(ana, "3", "a\r\n".repeat(2000)).andExpect(status().is3xxRedirection());
	}

	@Test
	void ratingNeedsAnAccountAndARealBook() throws Exception {
		mvc.perform(post("/books/{id}/review", DUNE).with(csrf()).param("rating", "5")).andExpect(redirectedUrl("/login"));
		mvc.perform(post("/books/999999/review").with(user(reader("ana"))).with(csrf()).param("rating", "5")).andExpect(status().isNotFound());
	}

	@Test
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	void readersRatingTheSameBookAtOnceAllCount() throws Exception {
		var ids = new ArrayList<Long>();
		var pool = Executors.newFixedThreadPool(8);
		try {
			for (int i = 0; i < 8; i++) {
				ids.add(readers.create("crowd" + i, "correct horse"));
			}
			var ratings = new ArrayList<Future<?>>();
			for (var id : ids) {
				ratings.add(pool.submit(() -> reviews.save(id, DUNE, 4, null)));
			}
			for (var rating : ratings) {
				rating.get();
			}
			assertThat(books.get(DUNE).ratingCount()).isEqualTo(8);
			assertThat(books.get(DUNE).ratingSum()).isEqualTo(32);
		}
		finally {
			pool.shutdown();
			// This test is not rolled back, so it cleans up after itself.
			ids.forEach(id -> reviews.delete(id, DUNE));
			db.sql("DELETE l FROM reading_lists l JOIN readers r ON r.id = l.reader_id WHERE r.username LIKE 'crowd%'").update();
			db.sql("DELETE FROM readers WHERE username LIKE 'crowd%'").update();
		}
	}
}
