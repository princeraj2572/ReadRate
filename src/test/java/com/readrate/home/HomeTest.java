package com.readrate.home;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.readrate.IntegrationTest;
import org.junit.jupiter.api.Test;

class HomeTest extends IntegrationTest {

	@Test
	void anyoneCanOpenTheHomePage() throws Exception {
		mvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
				.andExpect(content().string(containsString("Rate what you read")));
	}
}
