package com.readrate.recommend;

import com.readrate.account.Reader;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class RecommendationController {

	private static final int SIZE = 18;

	private final Recommender recommender;

	RecommendationController(Recommender recommender) {
		this.recommender = recommender;
	}

	@GetMapping("/for-you")
	String forYou(@AuthenticationPrincipal Reader me, Model model) {
		model.addAttribute("personal", recommender.knows(me.id()));
		model.addAttribute("picks", recommender.picks(me.id(), SIZE));
		return "for-you";
	}
}
