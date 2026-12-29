package com.seatlock.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;

/** Each test runs in a transaction that is undone at the end. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthApiTests {

	private static final String TOKEN = "seatlock_token";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private EntityManager entityManager;

	@Test
	void aVisitorRegistersAndBecomesACustomer() throws Exception {
		register(" Sam@Example.test ", "password1", "Sam Silva")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value("sam@example.test"))
				.andExpect(jsonPath("$.role").value("CUSTOMER"))
				.andExpect(jsonPath("$.passwordHash").doesNotExist())
				.andExpect(cookie().doesNotExist(TOKEN));

		assertThat(users.findByEmail("sam@example.test")).get()
				.satisfies(user -> assertThat(user.getPasswordHash()).startsWith("$2"));
	}

	@Test
	void aRoleInTheRegisterRequestIsIgnored() throws Exception {
		send(post("/api/auth/register"), """
				{"email":"sam@example.test","password":"password1","fullName":"Sam","role":"ADMIN"}""");

		assertThat(users.findByEmail("sam@example.test")).get().extracting(User::getRole).isEqualTo(Role.CUSTOMER);
	}

	@Test
	void anEmailCanBeUsedOnlyOnce() throws Exception {
		register("sam@example.test", "password1", "Sam").andExpect(status().isCreated());

		register("SAM@example.test", "password2", "Other")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("EMAIL_ALREADY_USED"));
	}

	@ParameterizedTest
	@CsvSource({
			"not-an-email,     password1, Sam",
			"'',               password1, Sam",
			"sam@example.test, short,     Sam",
			"sam@example.test, password1, ' '" })
	void wrongRegisterDataIsRefused(String email, String password, String fullName) throws Exception {
		register(email, password, fullName)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void aPasswordTooLongForBcryptIsRefused() throws Exception {
		register("sam@example.test", "é".repeat(37), "Sam").andExpect(status().isBadRequest());
	}

	@Test
	void missingFieldsAndBrokenJsonAreRefused() throws Exception {
		send(post("/api/auth/register"), "{}").andExpect(status().isBadRequest());
		send(post("/api/auth/login"), "{}").andExpect(status().isBadRequest());
		send(post("/api/auth/login"), "{broken").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("BAD_REQUEST"));
	}

	@Test
	void loginSetsASafeCookieThatIdentifiesTheUser() throws Exception {
		register("sam@example.test", "password1", "Sam");

		Cookie login = login("SAM@example.test", "password1")
				.andExpect(status().isOk())
				.andExpect(cookie().httpOnly(TOKEN, true))
				.andExpect(cookie().sameSite(TOKEN, "Lax"))
				.andExpect(cookie().maxAge(TOKEN, 8 * 60 * 60))
				.andReturn().getResponse().getCookie(TOKEN);

		mvc.perform(get("/api/auth/me").cookie(login))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value("sam@example.test"));
	}

	@Test
	void theCookieIsSecureOverHttps() throws Exception {
		register("sam@example.test", "password1", "Sam");

		send(post("/api/auth/login").secure(true), """
				{"email":"sam@example.test","password":"password1"}""")
				.andExpect(cookie().secure(TOKEN, true));
	}

	@Test
	void wrongLoginDetailsGiveTheSameErrorAndNoCookie() throws Exception {
		register("sam@example.test", "password1", "Sam");

		for (ResultActions result : new ResultActions[] { login("sam@example.test", "wrong-password"),
				login("nobody@example.test", "password1") }) {
			result.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("WRONG_LOGIN_DETAILS"))
					.andExpect(cookie().doesNotExist(TOKEN));
		}
	}

	@Test
	void logoutClearsTheCookie() throws Exception {
		mvc.perform(withCsrf(post("/api/auth/logout")).cookie(registerAndLogin()))
				.andExpect(status().isNoContent())
				.andExpect(cookie().maxAge(TOKEN, 0));
	}

	@Test
	void aVisitorIsAskedToLogIn() throws Exception {
		mvc.perform(get("/api/auth/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("NOT_LOGGED_IN"));
		mvc.perform(get("/api/auth/me").cookie(new Cookie(TOKEN, "fake")))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void aBlockedUserIsStoppedOnTheNextRequestAndCannotLogIn() throws Exception {
		Cookie login = registerAndLogin();
		change("status = com.seatlock.auth.UserStatus.BLOCKED");

		mvc.perform(get("/api/auth/me").cookie(login))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("ACCOUNT_BLOCKED"))
				.andExpect(cookie().maxAge(TOKEN, 0));
		login("sam@example.test", "password1")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("ACCOUNT_BLOCKED"))
				.andExpect(cookie().doesNotExist(TOKEN));
	}

	@Test
	void postRequestsNeedTheCsrfToken() throws Exception {
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"));
	}

	@Test
	void theFirstAnswerGivesTheBrowserACsrfToken() throws Exception {
		Cookie csrf = mvc.perform(get("/api/auth/me"))
				.andExpect(cookie().httpOnly("XSRF-TOKEN", false))
				.andReturn().getResponse().getCookie("XSRF-TOKEN");

		mvc.perform(post("/api/auth/logout").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue()))
				.andExpect(status().isNoContent());
	}

	/** Otherwise two requests sent at the same moment would break each other. */
	@Test
	void theCsrfTokenStaysTheSameWhileLoggedIn() throws Exception {
		mvc.perform(withCsrf(get("/api/auth/me")).cookie(registerAndLogin()))
				.andExpect(status().isOk())
				.andExpect(cookie().doesNotExist("XSRF-TOKEN"));
	}

	private Cookie registerAndLogin() throws Exception {
		register("sam@example.test", "password1", "Sam");
		return login("sam@example.test", "password1").andReturn().getResponse().getCookie(TOKEN);
	}

	private ResultActions register(String email, String password, String fullName) throws Exception {
		return send(post("/api/auth/register"), """
				{"email":"%s","password":"%s","fullName":"%s"}""".formatted(email, password, fullName));
	}

	private ResultActions login(String email, String password) throws Exception {
		return send(post("/api/auth/login"), """
				{"email":"%s","password":"%s"}""".formatted(email, password));
	}

	private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
		return mvc.perform(withCsrf(request).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private static MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder request) {
		return request.cookie(new Cookie("XSRF-TOKEN", "test-token")).header("X-XSRF-TOKEN", "test-token");
	}

	private void change(String assignment) {
		entityManager.createQuery("update User set " + assignment + " where email = 'sam@example.test'")
				.executeUpdate();
		entityManager.clear();
	}

}
