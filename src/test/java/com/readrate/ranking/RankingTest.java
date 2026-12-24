package com.readrate.ranking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.readrate.IntegrationTest;
import com.readrate.book.Book;
import com.readrate.book.BookRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RankingTest extends IntegrationTest {

	private static final long DUNE = 25;
	private static final long HOBBIT = 36;
	private static final long CIRCE = 42;

	@Autowired
	private BookRepository books;

	private void rated(long bookId, int count, int sum) {
		db.sql("UPDATE books SET rating_count = ?, rating_sum = ? WHERE id = ?").params(count, sum, bookId).update();
	}

	@Test
	void aFewPerfectRatingsDoNotBeatManyGoodOnes() {
		rated(DUNE, 2, 10);
		rated(HOBBIT, 200, 920);
		rated(CIRCE, 50, 100);
		assertThat(books.ranked(null, 50)).extracting(Book::title).containsExactly("The Hobbit", "Dune", "Circe");
	}

	@Test
	void eachGenreHasItsOwnRanking() {
		rated(DUNE, 20, 90);
		rated(HOBBIT, 20, 80);
		rated(CIRCE, 20, 95);
		assertThat(books.ranked("fantasy", 50)).extracting(Book::title).containsExactly("Circe", "The Hobbit");
		assertThat(books.ranked("classics", 50)).extracting(Book::title).containsExactly("Dune", "The Hobbit");
		assertThat(books.ranked("classics", 1)).hasSize(1);
	}

	@Test
	void thePageIsOpenToEveryone() throws Exception {
		mvc.perform(get("/rankings")).andExpect(status().isOk()).andExpect(content().string(containsString("Nothing is ranked here yet")));
		rated(DUNE, 20, 90);
		mvc.perform(get("/rankings").param("genre", "classics")).andExpect(content().string(containsString("Dune")));
		mvc.perform(get("/rankings").param("genre", "nope")).andExpect(status().isNotFound());
	}
}
