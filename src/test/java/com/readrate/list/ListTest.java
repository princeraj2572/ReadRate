package com.readrate.list;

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

import java.time.LocalDate;

import com.readrate.IntegrationTest;
import com.readrate.account.Reader;
import com.readrate.account.ReaderService;
import com.readrate.book.Book;
import com.readrate.reading.ReadingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class ListTest extends IntegrationTest {

	private static final long DUNE = 25;

	@Autowired
	private ListService lists;

	@Autowired
	private ReadingService readings;

	@Autowired
	private ReaderService readers;

	private Reader ana;
	private Reader ben;

	@BeforeEach
	void setUp() {
		readers.create("ana", "correct horse");
		readers.create("ben", "correct horse");
		ana = readers.loadUserByUsername("ana");
		ben = readers.loadUserByUsername("ben");
	}

	private ResultActions send(Reader reader, String path, String... params) throws Exception {
		var request = post(path).with(user(reader)).with(csrf());
		for (int i = 0; i < params.length; i += 2) {
			request.param(params[i], params[i + 1]);
		}
		return mvc.perform(request);
	}

	@Test
	void everyoneStartsWithWantToRead() throws Exception {
		assertThat(lists.of(ana.id())).singleElement().satisfies(list -> {
			assertThat(list.name()).isEqualTo("Want to read");
			assertThat(list.isDefault()).isTrue();
		});
		var id = lists.of(ana.id()).get(0).id();
		send(ana, "/lists/" + id + "/delete").andExpect(status().isNotFound());
		send(ana, "/lists/" + id, "name", "Renamed", "isPublic", "true");
		assertThat(lists.of(ana.id()).get(0)).satisfies(list -> {
			assertThat(list.name()).isEqualTo("Want to read");
			assertThat(list.isPublic()).isTrue();
		});
	}

	@Test
	void booksAreAddedOnceAndRemoved() throws Exception {
		var id = lists.create(ana.id(), "Holiday");
		send(ana, "/lists/" + id + "/books", "bookId", "25").andExpect(redirectedUrl("/books/25"));
		send(ana, "/lists/" + id + "/books", "bookId", "25").andExpect(redirectedUrl("/books/25"));
		assertThat(lists.books(id)).extracting(Book::title).containsExactly("Dune");
		assertThat(lists.holding(ana.id(), DUNE)).containsExactly(id);
		mvc.perform(get("/lists").with(user(ana))).andExpect(content().string(containsString("Holiday")));
		mvc.perform(get("/books/25").with(user(ana))).andExpect(content().string(containsString("Holiday")));
		send(ana, "/lists/" + id + "/books", "bookId", "999999").andExpect(status().isNotFound());

		send(ana, "/lists/" + id + "/books/25/delete", "stay", "true").andExpect(redirectedUrl("/lists/" + id));
		assertThat(lists.books(id)).isEmpty();
	}

	@Test
	void aNewListCanStartWithABook() throws Exception {
		send(ana, "/lists", "name", " Holiday ", "bookId", "25").andExpect(redirectedUrl("/books/25"));
		assertThat(lists.of(ana.id())).anySatisfy(list -> {
			assertThat(list.name()).isEqualTo("Holiday");
			assertThat(list.size()).isEqualTo(1);
		});
	}

	@Test
	void listNamesAreChecked() throws Exception {
		lists.create(ana.id(), "Holiday");
		send(ana, "/lists", "name", "holiday").andExpect(flash().attribute("toast", "You already have a list with that name."));
		send(ana, "/lists", "name", "  ").andExpect(flash().attribute("toast", "Give the list a name."));
		send(ana, "/lists", "name", "a".repeat(81)).andExpect(flash().attribute("toast", containsString("80 characters")));
		assertThat(lists.of(ana.id())).hasSize(2);
	}

	@Test
	void privateListsAreHiddenUntilShared() throws Exception {
		var id = lists.create(ana.id(), "<b>Secret</b>");
		mvc.perform(get("/lists/" + id)).andExpect(status().isNotFound());
		mvc.perform(get("/lists/" + id).with(user(ben))).andExpect(status().isNotFound());

		lists.change(ana.id(), id, "<b>Secret</b>", true);
		mvc.perform(get("/lists/" + id))
				.andExpect(content().string(containsString("&lt;b&gt;Secret")))
				.andExpect(content().string(not(containsString("Delete list"))));
	}

	@Test
	void onlyTheOwnerCanChangeAList() throws Exception {
		var id = lists.create(ana.id(), "Holiday");
		lists.change(ana.id(), id, "Holiday", true);
		send(ben, "/lists/" + id, "name", "Mine now").andExpect(status().isNotFound());
		send(ben, "/lists/" + id + "/books", "bookId", "25").andExpect(status().isNotFound());
		send(ben, "/lists/" + id + "/books/25/delete").andExpect(status().isNotFound());
		send(ben, "/lists/" + id + "/delete").andExpect(status().isNotFound());
		mvc.perform(get("/lists")).andExpect(redirectedUrl("/login"));
		assertThat(lists.of(ana.id())).hasSize(2);
	}

	@Test
	void startingOrFinishingABookTakesItOffWantToRead() {
		var want = lists.of(ana.id()).get(0).id();
		lists.add(ana.id(), want, DUNE);
		lists.add(ana.id(), want, 36);
		readings.start(ana.id(), DUNE);
		readings.finish(ana.id(), 36, LocalDate.now());
		assertThat(lists.books(want)).isEmpty();
	}
}
