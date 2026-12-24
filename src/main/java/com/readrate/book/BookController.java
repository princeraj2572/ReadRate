package com.readrate.book;

import java.util.List;

import com.readrate.account.Reader;
import com.readrate.list.ListService;
import com.readrate.reading.ReadingService;
import com.readrate.review.ReviewService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
class BookController {

	/** The numbers are text, so that a typing mistake can be shown again together with its message. */
	record NewBook(
			@NotNull(message = "Enter the title.") @Size(max = 200, message = "Use at most 200 characters.") String title,
			@NotNull(message = "Enter the author.") @Size(max = 120, message = "Use at most 120 characters.") String author,
			@NotNull(message = "Choose a genre.") String genre,
			@Pattern(regexp = "[1-9]\\d{0,2}|1\\d{3}|20\\d{2}", message = "Enter a year, like 2019.") String publishedYear,
			@Pattern(regexp = "[1-9]\\d{0,4}", message = "Enter a page count, like 320.") String pages,
			@Size(max = 1000, message = "Use at most 1,000 characters.") String description) {
	}

	private final BookRepository books;
	private final ReviewService reviews;
	private final ReadingService readings;
	private final ListService lists;

	BookController(BookRepository books, ReviewService reviews, ReadingService readings, ListService lists) {
		this.books = books;
		this.reviews = reviews;
		this.readings = readings;
		this.lists = lists;
	}

	@InitBinder("form")
	void trimText(WebDataBinder binder) {
		binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
	}

	@ModelAttribute("genres")
	List<Genre> genres() {
		return books.genres();
	}

	@GetMapping("/books")
	String list(@RequestParam(required = false) String q, @RequestParam(required = false) String genre,
			@RequestParam(defaultValue = "POPULAR") Sort sort, @RequestParam(defaultValue = "1") int page, Model model) {
		page = Math.max(1, page);
		model.addAttribute("results", books.search(q, genre, sort, page));
		model.addAttribute("q", q);
		model.addAttribute("genre", genre);
		model.addAttribute("sort", sort);
		model.addAttribute("sorts", Sort.values());
		model.addAttribute("page", page);
		return "books";
	}

	@GetMapping("/books/{id:\\d+}")
	String show(@AuthenticationPrincipal Reader me, @PathVariable long id, Model model) {
		model.addAttribute("book", books.get(id));
		model.addAttribute("bookGenres", books.genresOf(id));
		model.addAttribute("reviews", reviews.ofBook(id));
		model.addAttribute("spread", reviews.spread(id));
		if (me != null) {
			model.addAttribute("mine", reviews.find(me.id(), id).orElse(null));
			model.addAttribute("readings", readings.ofBook(me.id(), id));
			model.addAttribute("lists", lists.of(me.id()));
			model.addAttribute("holding", lists.holding(me.id(), id));
		}
		return "book";
	}

	@GetMapping("/books/new")
	String add(@ModelAttribute("form") NewBook form) {
		return "book-new";
	}

	@PostMapping("/books")
	String add(@Valid @ModelAttribute("form") NewBook form, BindingResult errors, @ModelAttribute("genres") List<Genre> genres,
			RedirectAttributes redirect) {
		if (form.genre() != null && genres.stream().noneMatch(g -> g.slug().equals(form.genre()))) {
			errors.rejectValue("genre", "unknown", "Choose a genre.");
		}
		if (errors.hasErrors()) {
			return "book-new";
		}
		try {
			var id = books.add(form.title(), form.author(), number(form.publishedYear()), number(form.pages()), form.description(),
					form.genre());
			redirect.addFlashAttribute("toast", "Book added");
			return "redirect:/books/" + id;
		}
		catch (DuplicateKeyException e) {
			errors.rejectValue("title", "exists", "This book is already in ReadRate. Search for it instead.");
			return "book-new";
		}
	}

	private static Integer number(String text) {
		return text == null ? null : Integer.valueOf(text);
	}
}
