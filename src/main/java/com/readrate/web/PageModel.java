package com.readrate.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** What the layout needs on every page. */
@ControllerAdvice
class PageModel {

	@ModelAttribute("path")
	String path(HttpServletRequest request) {
		return request.getRequestURI();
	}
}
