package com.readrate.book;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.readrate.IntegrationTest;
import com.readrate.account.ReaderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class BookTest extends IntegrationTest {

	@Autowired
	private BookRepository books;

	@Autowired
	private ReaderService readers;

	private RequestPostProcessor ana;

	@BeforeEach
	void setUp() {
		readers.create("ana", "correct horse");
		ana = user(readers.loadUserByUsername("ana"));
	}

	private long count(String q, String genre) {
		return books.search(q, genre, Sort.POPULAR, 1).total();
	}

	private MockHttpServletRequestBuilder newBook(String title) {
		return post("/books").with(ana).with(csrf()).param("title", title).param("author", "Someone New").param("genre", "fantasy");
	}

	@Test
	void searchFindsTitlesAndAuthorsIgnoringCaseAndAccents() {
		assertThat(books.search("hobbit", null, Sort.POPULAR, 1).books()).extracting(Book::title).containsExactly("The Hobbit");
		assertThat(count("bronte", null)).isEqualTo(2);
		assertThat(count("no such book", null)).isZero();
	}

	@Test
	void searchTakesWildcardsLiterally() {
		assertThat(count("%", null)).isZero();
		assertThat(count("_", null)).isZero();
		assertThat(count("\\", null)).isZero();
	}

	@Test
	void aBookIsFoundUnderEachOfItsGenres() {
		assertThat(count("dune", "science-fiction")).isEqualTo(1);
		assertThat(count("dune", "classics")).isEqualTo(1);
		assertThat(count("dune", "romance")).isZero();
	}

	@Test
	void pagesDoNotOverlap() {
		var first = books.search(null, null, Sort.TITLE, 1);
		var second = books.search(null, null, Sort.TITLE, 2);
		assertThat(first.books()).hasSize(BookRepository.PAGE_SIZE).doesNotContainAnyElementsOf(second.books());
		assertThat(first.total()).isGreaterThan(90);
	}

	@Test
	void theCatalogueIsOpenToEveryone() throws Exception {
		mvc.perform(get("/books").param("q", "hobbit").param("genre", "fantasy").param("sort", "TOP"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("The Hobbit")));
		mvc.perform(get("/books").param("q", "zzz")).andExpect(content().string(containsString("No books match")));
		mvc.perform(get("/books").param("page", "0")).andExpect(status().isOk());
		mvc.perform(get("/books").param("page", "2000000000")).andExpect(status().isOk());
		mvc.perform(get("/books").param("sort", "nonsense")).andExpect(status().isBadRequest());
	}

	@Test
	void aBookHasItsOwnPage() throws Exception {
		mvc.perform(get("/books/1")).andExpect(status().isOk()).andExpect(content().string(containsString("Khaled Hosseini")));
		mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
	}

	@Test
	void readersCanAddAMissingBook() throws Exception {
		mvc.perform(newBook("  <script>alert(1)</script> ").param("publishedYear", "2020").param("pages", ""))
				.andExpect(redirectedUrlPattern("/books/*"));
		var added = books.search("<script>", null, Sort.POPULAR, 1).books().get(0);
		assertThat(added.title()).isEqualTo("<script>alert(1)</script>");
		assertThat(added.genre()).isEqualTo("fantasy");
		mvc.perform(get("/books/" + added.id()))
				.andExpect(content().string(containsString("&lt;script&gt;alert(1)")))
				.andExpect(content().string(not(containsString("<script>alert(1)"))));
	}

	@Test
	void aBookIsAddedOnlyOnceAndOnlyWithGoodDetails() throws Exception {
		mvc.perform(newBook("Fresh")).andExpect(status().is3xxRedirection());
		mvc.perform(newBook("fresh")).andExpect(content().string(containsString("already in ReadRate")));
		mvc.perform(newBook(" ")).andExpect(content().string(containsString("Enter the title.")));
		mvc.perform(newBook("Long").param("pages", "-4")).andExpect(content().string(containsString("Enter a page count")));
		mvc.perform(newBook("Year").param("publishedYear", "soon")).andExpect(content().string(containsString("Enter a year")));
		mvc.perform(post("/books").with(ana).with(csrf()).param("title", "X").param("author", "Y").param("genre", "nope"))
				.andExpect(content().string(containsString("Choose a genre.")));
	}

	@Test
	void addingABookNeedsAnAccount() throws Exception {
		mvc.perform(get("/books/new")).andExpect(redirectedUrl("/login"));
	}
}
