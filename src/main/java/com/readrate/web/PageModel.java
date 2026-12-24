package com.readrate.web;

import java.util.List;

import com.readrate.account.Reader;
import com.readrate.reading.Reading;
import com.readrate.reading.ReadingService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.thymeleaf.context.LazyContextVariable;

/** What the layout needs on every page. */
@ControllerAdvice
class PageModel {

	private final ReadingService readings;

	PageModel(ReadingService readings) {
		this.readings = readings;
	}

	@ModelAttribute("path")
	String path(HttpServletRequest request) {
		return request.getRequestURI();
	}

	/** The signed-in reader, or null. */
	@ModelAttribute("me")
	Reader me(@AuthenticationPrincipal Reader reader) {
		return reader;
	}

	/** Loaded only when a page shows it, so redirects and the error page do not need the database. */
	@ModelAttribute("nowReading")
	LazyContextVariable<List<Reading>> nowReading(@AuthenticationPrincipal Reader reader) {
		return new LazyContextVariable<>() {
			@Override
			protected List<Reading> loadValue() {
				return reader == null ? List.of() : readings.open(reader.id());
			}
		};
	}
}
