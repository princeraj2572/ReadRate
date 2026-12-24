package com.readrate.account;

import java.nio.charset.StandardCharsets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
class AccountController {

	private static final int BCRYPT_MAX_BYTES = 72;

	record SignUp(
			@NotNull @Pattern(regexp = "\\w{3,20}", message = "Use 3 to 20 letters, numbers or underscores.") String username,
			@NotNull @Size(min = 8, message = "Use at least 8 characters.") String password) {
	}

	private final ReaderService readers;

	AccountController(ReaderService readers) {
		this.readers = readers;
	}

	@GetMapping("/login")
	String login() {
		return "login";
	}

	@GetMapping("/signup")
	String signUp(@ModelAttribute("form") SignUp form) {
		return "signup";
	}

	@PostMapping("/signup")
	String signUp(@Valid @ModelAttribute("form") SignUp form, BindingResult errors, HttpServletRequest request) throws ServletException {
		if (form.password() != null && form.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
			errors.rejectValue("password", "long", "Use a shorter password.");
		}
		if (errors.hasErrors()) {
			return "signup";
		}
		try {
			readers.create(form.username(), form.password());
		}
		catch (DuplicateKeyException e) {
			errors.rejectValue("username", "taken", "That username is taken.");
			return "signup";
		}
		request.getSession();
		request.changeSessionId();
		request.login(form.username(), form.password());
		return "redirect:/";
	}
}
