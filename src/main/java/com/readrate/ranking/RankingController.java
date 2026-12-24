package com.readrate.ranking;

import com.readrate.book.BookRepository;
import com.readrate.web.NotFoundException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class RankingController {

	private static final int LENGTH = 50;

	private final BookRepository books;

	RankingController(BookRepository books) {
		this.books = books;
	}

	@GetMapping("/rankings")
	String rankings(@RequestParam(defaultValue = "") String genre, Model model) {
		var genres = books.genres();
		var name = genre.isEmpty() ? "all genres"
				: genres.stream().filter(g -> g.slug().equals(genre)).findFirst().orElseThrow(NotFoundException::new).name();
		model.addAttribute("genres", genres);
		model.addAttribute("genre", genre);
		model.addAttribute("genreName", name);
		model.addAttribute("ranked", books.ranked(genre.isEmpty() ? null : genre, LENGTH));
		return "rankings";
	}
}
