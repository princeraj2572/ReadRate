package com.readrate.review;

import com.readrate.account.Reader;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
class ReviewController {

	private static final int MAX_LENGTH = 5000;

	private final ReviewService reviews;

	ReviewController(ReviewService reviews) {
		this.reviews = reviews;
	}

	@PostMapping("/books/{id}/review")
	String save(@AuthenticationPrincipal Reader me, @PathVariable long id, @RequestParam @Min(1) @Max(5) int rating,
			@RequestParam(defaultValue = "") String body, RedirectAttributes redirect) {
		// Browsers send line breaks as two characters, but count them as one against maxlength.
		var text = body.replace("\r\n", "\n").strip();
		if (text.length() > MAX_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		reviews.save(me.id(), id, rating, text.isEmpty() ? null : text);
		redirect.addFlashAttribute("toast", text.isEmpty() ? "Rating saved" : "Review saved");
		redirect.addFlashAttribute("rated", true);
		return "redirect:/books/" + id;
	}

	@PostMapping("/books/{id}/review/delete")
	String delete(@AuthenticationPrincipal Reader me, @PathVariable long id, RedirectAttributes redirect) {
		reviews.delete(me.id(), id);
		redirect.addFlashAttribute("toast", "Rating removed");
		return "redirect:/books/" + id;
	}
}
