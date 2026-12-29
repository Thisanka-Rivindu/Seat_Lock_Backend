package com.seatlock.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.seatlock.common.security.JwtService;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;

/** Each test runs in a transaction that is undone at the end. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminUserApiTests {

	private static final String PASSWORD = "password1";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtService jwtService;

	@Autowired
	private EntityManager entityManager;

	private User admin;

	private User customer;

	@BeforeEach
	void createUsers() {
		users.deleteAllInBatch();
		admin = save("admin@example.test", "The Admin", Role.ADMIN);
		customer = save("sam@example.test", "Sam Silva", Role.CUSTOMER);
	}

	@Test
	void anAdminSeesAllUsersNewestFirst() throws Exception {
		search("")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].email", contains("sam@example.test", "admin@example.test")))
				.andExpect(jsonPath("$.items[0].role").value("CUSTOMER"))
				.andExpect(jsonPath("$.items[0].status").value("ACTIVE"))
				.andExpect(jsonPath("$.items[0].passwordHash").doesNotExist())
				.andExpect(jsonPath("$.totalItems").value(2));
	}

	@Test
	void anAdminSearchesByPartOfTheEmailOrName() throws Exception {
		save("nimal@example.test", "Nimal SILVA", Role.ORGANIZER);

		search("silva").andExpect(
				jsonPath("$.items[*].email", containsInAnyOrder("sam@example.test", "nimal@example.test")));
		search(" NIMAL@ ").andExpect(jsonPath("$.items[*].email", contains("nimal@example.test")));
		search("nobody").andExpect(jsonPath("$.items", hasSize(0)));
	}

	@Test
	void specialSearchCharactersAreNormalText() throws Exception {
		search("%").andExpect(jsonPath("$.items", hasSize(0)));
		search("_").andExpect(jsonPath("$.items", hasSize(0)));
	}

	@Test
	void usersComeInPagesOfTwenty() throws Exception {
		for (int i = 0; i < 19; i++) {
			save("user" + i + "@example.test", "User", Role.CUSTOMER);
		}

		search("").andExpect(jsonPath("$.items", hasSize(20))).andExpect(jsonPath("$.totalPages").value(2));
		mvc.perform(get("/api/admin/users").param("page", "1").cookie(loginCookie(admin)))
				.andExpect(jsonPath("$.items[*].email", contains("admin@example.test")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "-1", "2000000000", "abc" })
	void aWrongPageNumberIsRefused(String page) throws Exception {
		mvc.perform(get("/api/admin/users").param("page", page).cookie(loginCookie(admin)))
				.andExpect(status().isBadRequest());
	}

	@Test
	void anAdminChangesACustomerIntoAnOrganizer() throws Exception {
		act(customer, "make-organizer").andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ORGANIZER"));

		assertThat(reload(customer).getRole()).isEqualTo(Role.ORGANIZER);
		// The user does not need to log in again
		mvc.perform(get("/api/auth/me").cookie(loginCookie(customer)))
				.andExpect(jsonPath("$.role").value("ORGANIZER"));
	}

	@Test
	void onlyACustomerCanBecomeAnOrganizer() throws Exception {
		act(admin, "make-organizer").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("NOT_A_CUSTOMER"));

		assertThat(reload(admin).getRole()).isEqualTo(Role.ADMIN);
	}

	@ParameterizedTest
	@EnumSource(value = Role.class, names = { "CUSTOMER", "ORGANIZER" })
	void aBlockedUserIsStoppedUntilUnblocked(Role role) throws Exception {
		User user = save("user@example.test", "User", role);
		Cookie oldLogin = loginCookie(user);

		act(user, "block").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("BLOCKED"));
		assertThat(reload(user).getStatus()).isEqualTo(UserStatus.BLOCKED);
		mvc.perform(get("/api/auth/me").cookie(oldLogin)).andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("ACCOUNT_BLOCKED"));
		login("user@example.test").andExpect(status().isUnauthorized());

		act(user, "unblock").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
		assertThat(reload(user).getStatus()).isEqualTo(UserStatus.ACTIVE);
		login("user@example.test").andExpect(status().isOk());
	}

	@Test
	void anAdminCannotBlockThemselvesOrAnotherAdmin() throws Exception {
		User otherAdmin = save("other@example.test", "Other Admin", Role.ADMIN);

		for (User target : new User[] { admin, otherAdmin }) {
			act(target, "block").andExpect(status().isConflict())
					.andExpect(jsonPath("$.code").value("CANNOT_BLOCK_ADMIN"));
			assertThat(reload(target).getStatus()).isEqualTo(UserStatus.ACTIVE);
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "make-organizer", "block", "unblock" })
	void anUnknownUserIsNotFound(String action) throws Exception {
		mvc.perform(withCsrf(post("/api/admin/users/{id}/{action}", 999_999_999L, action)).cookie(loginCookie(admin)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
	}

	@ParameterizedTest
	@EnumSource(value = Role.class, names = { "CUSTOMER", "ORGANIZER" })
	void otherRolesAreRefused(Role role) throws Exception {
		Cookie login = loginCookie(save("user@example.test", "User", role));

		mvc.perform(get("/api/admin/users").cookie(login)).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
		for (String action : new String[] { "make-organizer", "block", "unblock" }) {
			mvc.perform(withCsrf(post("/api/admin/users/{id}/{action}", customer.getId(), action)).cookie(login))
					.andExpect(status().isForbidden());
		}
		assertThat(reload(customer).getRole()).isEqualTo(Role.CUSTOMER);
		assertThat(reload(customer).getStatus()).isEqualTo(UserStatus.ACTIVE);
	}

	@Test
	void aVisitorIsAskedToLogIn() throws Exception {
		mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
		mvc.perform(withCsrf(post("/api/admin/users/{id}/block", customer.getId())))
				.andExpect(status().isUnauthorized());
	}

	private User save(String email, String fullName, Role role) {
		return users.saveAndFlush(new User(email, passwordEncoder.encode(PASSWORD), fullName, role, Instant.now()));
	}

	/** Reads the user from MySQL again, to be sure that the change was saved. */
	private User reload(User user) {
		entityManager.flush();
		entityManager.clear();
		return users.findById(user.getId()).orElseThrow();
	}

	private Cookie loginCookie(User user) {
		return new Cookie("seatlock_token", jwtService.createToken(user.getId()));
	}

	private ResultActions search(String text) throws Exception {
		return mvc.perform(get("/api/admin/users").param("search", text).cookie(loginCookie(admin)));
	}

	private ResultActions act(User target, String action) throws Exception {
		return mvc.perform(
				withCsrf(post("/api/admin/users/{id}/{action}", target.getId(), action)).cookie(loginCookie(admin)));
	}

	private ResultActions login(String email) throws Exception {
		return mvc.perform(withCsrf(post("/api/auth/login")).contentType(MediaType.APPLICATION_JSON).content("""
				{"email":"%s","password":"%s"}""".formatted(email, PASSWORD)));
	}

	private static MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder request) {
		return request.cookie(new Cookie("XSRF-TOKEN", "test-token")).header("X-XSRF-TOKEN", "test-token");
	}

}
