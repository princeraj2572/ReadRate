package com.readrate.home;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import com.readrate.IntegrationTest;
import com.readrate.account.ReaderService;
import com.readrate.reading.ReadingService;
import com.readrate.review.ReviewService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class HomeTest extends IntegrationTest {

	@Autowired
	private ReaderService readers;

	@Autowired
	private ReadingService readings;

	@Autowired
	private ReviewService reviews;

	@Test
	void visitorsSeeWhatTheSiteIsFor() throws Exception {
		mvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
				.andExpect(content().string(containsString("Rate what you read")))
				.andExpect(content().string(not(containsString("Latest reviews"))));
	}

	@Test
	void readersSeeTheirYear() throws Exception {
		var ana = readers.create("ana", "correct horse");
		var signedIn = user(readers.loadUserByUsername("ana"));
		mvc.perform(get("/").with(signedIn)).andExpect(content().string(containsString("starts your shelf")));

		readings.start(ana, 25);
		readings.finish(ana, 36, LocalDate.now());
		reviews.save(ana, 36, 5, "Second breakfast is a good idea.");
		mvc.perform(get("/").with(signedIn))
				.andExpect(content().string(containsString("1 book finished, 310 pages")))
				.andExpect(content().string(containsString("finished it")))
				.andExpect(content().string(containsString("Second breakfast")))
				.andExpect(content().string(containsString("<a class=\"book-title\" href=\"/books/36\">The Hobbit</a>")))
				.andExpect(content().string(containsString("Picked for you")));
	}
}
