package com.readrate.web;

import com.readrate.account.Reader;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** What the layout needs on every page. */
@ControllerAdvice
class PageModel {

	@ModelAttribute("path")
	String path(HttpServletRequest request) {
		return request.getRequestURI();
	}

	/** The signed-in reader, or null. */
	@ModelAttribute("me")
	Reader me(@AuthenticationPrincipal Reader reader) {
		return reader;
	}
}
