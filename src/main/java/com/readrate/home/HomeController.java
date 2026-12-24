package com.readrate.home;

import java.time.Year;

import com.readrate.account.Reader;
import com.readrate.book.BookRepository;
import com.readrate.reading.ReadingService;
import com.readrate.recommend.Recommender;
import com.readrate.review.ReviewService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class HomeController {

	private final BookRepository books;
	private final ReviewService reviews;
	private final ReadingService readings;
	private final Recommender recommender;

	HomeController(BookRepository books, ReviewService reviews, ReadingService readings, Recommender recommender) {
		this.books = books;
		this.reviews = reviews;
		this.readings = readings;
		this.recommender = recommender;
	}

	@GetMapping("/")
	String home(@AuthenticationPrincipal Reader me, Model model) {
		model.addAttribute("latest", reviews.latest(6));
		if (me == null) {
			// A new site has no ratings yet, so the shelf falls back to the start of the catalogue.
			model.addAttribute("top", books.best(24));
			model.addAttribute("genres", books.genres());
			return "welcome";
		}
		model.addAttribute("shelf", readings.year(me.id(), Year.now().getValue()));
		model.addAttribute("open", readings.open(me.id()));
		model.addAttribute("picks", recommender.picks(me.id(), 6));
		return "home";
	}
}
