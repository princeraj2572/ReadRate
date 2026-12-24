package com.readrate.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.readrate.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

class AccountTest extends IntegrationTest {

	private ResultActions signUp(String username, String password) throws Exception {
		return mvc.perform(post("/signup").with(csrf()).param("username", username).param("password", password));
	}

	@Test
	void signingUpHashesThePasswordAndSignsIn() throws Exception {
		var session = (MockHttpSession) signUp("ana", "correct horse")
				.andExpect(redirectedUrl("/"))
				.andReturn().getRequest().getSession();

		mvc.perform(get("/").session(session))
				.andExpect(content().string(containsString("ana")))
				.andExpect(content().string(containsString("Sign out")));
		assertThat(db.sql("SELECT password_hash FROM readers WHERE username = 'ana'").query(String.class).single())
				.startsWith("{bcrypt}");
	}

	@Test
	void aUsernameCanBeUsedOnlyOnceWhateverItsCase() throws Exception {
		signUp("ana", "correct horse");
		signUp("ANA", "another password")
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("That username is taken.")));
	}

	@Test
	void badDetailsAreExplained() throws Exception {
		signUp("a b", "short")
				.andExpect(content().string(containsString("Use 3 to 20 letters, numbers or underscores.")))
				.andExpect(content().string(containsString("Use at least 8 characters.")));
		// BCrypt only accepts 72 bytes, and these are 40 characters of 2 bytes each.
		signUp("ana", "é".repeat(40)).andExpect(content().string(containsString("Use a shorter password.")));
		signUp("", "").andExpect(status().isOk());
	}

	@Test
	void signingInNeedsTheRightPassword() throws Exception {
		signUp("ana", "correct horse");
		mvc.perform(formLogin().user("ana").password("correct horse")).andExpect(authenticated().withUsername("ana"));
		mvc.perform(formLogin().user("ana").password("wrong")).andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
		mvc.perform(get("/login?error")).andExpect(content().string(containsString("username and password don't match")));
	}

	@Test
	void formsWithoutATokenAreRefused() throws Exception {
		mvc.perform(post("/signup").param("username", "ana").param("password", "correct horse")).andExpect(status().isForbidden());
	}
}
