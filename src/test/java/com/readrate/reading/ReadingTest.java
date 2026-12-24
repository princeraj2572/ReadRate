package com.readrate.reading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.Month;

import com.readrate.IntegrationTest;
import com.readrate.account.Reader;
import com.readrate.account.ReaderService;
import com.readrate.reading.ReadingService.InvalidDatesException;
import com.readrate.review.ReviewService;
import com.readrate.web.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ReadingTest extends IntegrationTest {

	private static final long DUNE = 25;
	private static final long HOBBIT = 36;
	private static final LocalDate TODAY = LocalDate.now();

	@Autowired
	private ReadingService readings;

	@Autowired
	private ReviewService reviews;

	@Autowired
	private ReaderService readers;

	private Reader ana;

	@BeforeEach
	void setUp() {
		readers.create("ana", "correct horse");
		ana = readers.loadUserByUsername("ana");
	}

	@Test
	void aBookIsStartedThenFinished() {
		readings.start(ana.id(), DUNE);
		readings.start(ana.id(), DUNE);
		assertThat(readings.open(ana.id())).singleElement().satisfies(r -> assertThat(r.startedOn()).isEqualTo(TODAY));

		readings.finish(ana.id(), DUNE, TODAY);
		assertThat(readings.open(ana.id())).isEmpty();
		assertThat(readings.year(ana.id(), TODAY.getYear()).readings()).extracting(Reading::title).containsExactly("Dune");
	}

	@Test
	void aBookCanBeReadAgain() {
		readings.finish(ana.id(), DUNE, LocalDate.of(2020, 5, 1));
		readings.finish(ana.id(), DUNE, LocalDate.of(2023, 5, 1));
		readings.start(ana.id(), DUNE);
		assertThat(readings.ofBook(ana.id(), DUNE)).hasSize(3);
		assertThat(readings.years(ana.id())).containsExactly(2023, 2020);
	}

	@Test
	void aYearAddsUp() {
		readings.finish(ana.id(), DUNE, LocalDate.of(2023, 1, 1));
		readings.finish(ana.id(), HOBBIT, LocalDate.of(2023, 12, 31));
		readings.finish(ana.id(), HOBBIT, LocalDate.of(2024, 1, 1));
		reviews.save(ana.id(), DUNE, 5, null);

		var year = readings.year(ana.id(), 2023);
		assertThat(year.pages()).isEqualTo(612 + 310);
		assertThat(year.averageRating()).isEqualTo(5.0);
		assertThat(year.months()).hasSize(12);
		assertThat(year.months().get(Month.DECEMBER)).extracting(Reading::title).containsExactly("The Hobbit");
		assertThat(readings.year(ana.id(), 1999).averageRating()).isNull();
	}

	@Test
	void impossibleDatesAreRefused() {
		readings.start(ana.id(), DUNE);
		var id = readings.open(ana.id()).get(0).id();
		assertThatThrownBy(() -> readings.finish(ana.id(), DUNE, TODAY.minusDays(1)))
				.isInstanceOf(InvalidDatesException.class).hasMessageContaining("before the start date");
		assertThatThrownBy(() -> readings.finish(ana.id(), HOBBIT, TODAY.plusDays(3)))
				.isInstanceOf(InvalidDatesException.class).hasMessageContaining("in the future");
		assertThatThrownBy(() -> readings.changeDates(ana.id(), id, TODAY, TODAY.minusYears(1))).isInstanceOf(InvalidDatesException.class);

		readings.finish(ana.id(), HOBBIT, TODAY);
		var finished = readings.ofBook(ana.id(), HOBBIT).get(0).id();
		readings.start(ana.id(), HOBBIT);
		assertThatThrownBy(() -> readings.changeDates(ana.id(), finished, null, null)).hasMessageContaining("already reading");
	}

	@Test
	void historyBelongsToItsReader() {
		readings.start(ana.id(), DUNE);
		var id = readings.open(ana.id()).get(0).id();
		readers.create("ben", "correct horse");
		var ben = readers.loadUserByUsername("ben").id();
		assertThatThrownBy(() -> readings.changeDates(ben, id, TODAY, TODAY)).isInstanceOf(NotFoundException.class);
		assertThatThrownBy(() -> readings.delete(ben, id)).isInstanceOf(NotFoundException.class);
		assertThat(readings.open(ana.id())).hasSize(1);
	}

	@Test
	void thePagesWork() throws Exception {
		mvc.perform(get("/history")).andExpect(redirectedUrl("/login"));
		mvc.perform(get("/history").with(user(ana))).andExpect(content().string(containsString("Your shelf is empty")));

		mvc.perform(post("/books/{id}/start", DUNE).with(user(ana)).with(csrf())).andExpect(status().is3xxRedirection());
		mvc.perform(get("/books/{id}", DUNE).with(user(ana))).andExpect(content().string(containsString("You started this")));
		mvc.perform(post("/books/{id}/finish", DUNE).with(user(ana)).with(csrf()).param("finishedOn", "2020-01-01"))
				.andExpect(flash().attribute("toast", "The finish date is before the start date."));
		mvc.perform(post("/books/{id}/finish", DUNE).with(user(ana)).with(csrf()).param("finishedOn", ""))
				.andExpect(flash().attribute("toast", "Added to your history"));
		mvc.perform(get("/history").with(user(ana))).andExpect(content().string(containsString("Dune")));
		mvc.perform(get("/history").with(user(ana)).param("year", "0")).andExpect(status().isBadRequest());

		var id = readings.ofBook(ana.id(), DUNE).get(0).id();
		mvc.perform(post("/history/{id}", id).with(user(ana)).with(csrf()).param("startedOn", "2022-02-01").param("finishedOn", "2022-02-09"))
				.andExpect(redirectedUrlPattern("/history?year=2022"));
		mvc.perform(post("/history/{id}/delete", id).with(user(ana)).with(csrf())).andExpect(status().is3xxRedirection());
		assertThat(readings.ofBook(ana.id(), DUNE)).isEmpty();
		mvc.perform(post("/books/999999/start").with(user(ana)).with(csrf())).andExpect(status().isNotFound());
	}
}
