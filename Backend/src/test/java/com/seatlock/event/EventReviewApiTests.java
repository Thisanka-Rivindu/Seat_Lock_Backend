package com.seatlock.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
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
class EventReviewApiTests {

	private static final Instant TOMORROW = Instant.now().plus(1, ChronoUnit.DAYS);

	private static final Instant YESTERDAY = Instant.now().minus(1, ChronoUnit.DAYS);

	@Autowired
	private MockMvc mvc;

	@Autowired
	private EventRepository events;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JwtService jwtService;

	@Autowired
	private EntityManager entityManager;

	private long organizerId;

	private Cookie organizer;

	private Cookie admin;

	@BeforeEach
	void createUsers() {
		organizerId = createUser("organizer@example.test", "Olivia Organizer", "ORGANIZER");
		organizer = loginCookie(organizerId);
		admin = loginCookie(createUser("reviewer@example.test", "The Reviewer", "ADMIN"));
	}

	@Test
	void anAdminSeesTheEventAndItsOrganizer() throws Exception {
		long id = createEvent(EventStatus.PENDING, TOMORROW);

		mvc.perform(get("/api/admin/events/" + id).cookie(admin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Concert"))
				.andExpect(jsonPath("$.version").value(0))
				.andExpect(jsonPath("$.organizerName").value("Olivia Organizer"))
				.andExpect(jsonPath("$.organizerEmail").value("organizer@example.test"))
				.andExpect(jsonPath("$.sections[0].name").value("VIP"));
		mvc.perform(get("/api/admin/events/999999999").cookie(admin)).andExpect(status().isNotFound());
	}

	@Test
	void anAdminListsEventsByStatus() throws Exception {
		long pending = createEvent(EventStatus.PENDING, TOMORROW);
		long approved = createEvent(EventStatus.APPROVED, TOMORROW);

		mvc.perform(get("/api/admin/events?status=PENDING").cookie(admin))
				.andExpect(jsonPath("$.items[*].id", contains((int) pending)))
				.andExpect(jsonPath("$.items[0].organizerName").value("Olivia Organizer"));
		mvc.perform(get("/api/admin/events").cookie(admin))
				.andExpect(jsonPath("$.items[*].id", contains((int) approved, (int) pending)));
		mvc.perform(get("/api/admin/events?status=WRONG").cookie(admin)).andExpect(status().isBadRequest());
	}

	@Test
	void anAdminApprovesAnEvent() throws Exception {
		long id = createEvent(EventStatus.PENDING, TOMORROW);

		review(id, "approve", "{\"version\":0}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"))
				.andExpect(jsonPath("$.version").value(1));

		assertThat(savedStatus(id)).isEqualTo(EventStatus.APPROVED);
	}

	@Test
	void anEventWhoseStartTimeHasPassedCannotBeApproved() throws Exception {
		long id = createEvent(EventStatus.PENDING, YESTERDAY);

		review(id, "approve", "{\"version\":0}").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("EVENT_STARTED"));

		assertThat(savedStatus(id)).isEqualTo(EventStatus.PENDING);
		review(id, "reject", "{\"version\":0,\"reason\":\"Too late\"}").andExpect(status().isOk());
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"version\":0}", "{\"version\":0,\"reason\":\"  \"}", "{\"reason\":\"No version\"}" })
	void aRejectionNeedsAReasonAndAVersion(String body) throws Exception {
		long id = createEvent(EventStatus.PENDING, TOMORROW);

		review(id, "reject", body).andExpect(status().isBadRequest());

		assertThat(savedStatus(id)).isEqualTo(EventStatus.PENDING);
	}

	@Test
	void theOrganizerSeesTheReasonFixesTheEventAndResubmitsIt() throws Exception {
		long id = createEvent(EventStatus.PENDING, TOMORROW);

		review(id, "reject", "{\"version\":0,\"reason\":\" Wrong venue \"}").andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"));
		mvc.perform(get("/api/organizer/events/" + id).cookie(organizer))
				.andExpect(jsonPath("$.rejectionReason").value("Wrong venue"));

		send(patch("/api/organizer/events/" + id), organizer, "{\"venue\":\"City Hall\"}").andExpect(status().isOk());
		resubmit(id, organizer).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.rejectionReason").isEmpty());

		assertThat(savedStatus(id)).isEqualTo(EventStatus.PENDING);
		review(id, "approve", "{\"version\":3}").andExpect(status().isOk());
	}

	@Test
	void anEventChangedAfterTheAdminLookedMustBeReviewedAgain() throws Exception {
		long id = createEvent(EventStatus.PENDING, TOMORROW);
		send(patch("/api/organizer/events/" + id), organizer, "{\"title\":\"Changed\"}").andExpect(status().isOk());

		for (String action : new String[] { "approve", "reject" }) {
			review(id, action, "{\"version\":0,\"reason\":\"Old\"}").andExpect(status().isConflict())
					.andExpect(jsonPath("$.code").value("EVENT_CHANGED"));
		}

		assertThat(savedStatus(id)).isEqualTo(EventStatus.PENDING);
	}

	@ParameterizedTest
	@EnumSource(value = EventStatus.class, names = "PENDING", mode = EnumSource.Mode.EXCLUDE)
	void onlyPendingEventsCanBeReviewed(EventStatus status) throws Exception {
		long id = createEvent(status, TOMORROW);

		for (String action : new String[] { "approve", "reject" }) {
			review(id, action, "{\"version\":0,\"reason\":\"Reason\"}").andExpect(status().isConflict())
					.andExpect(jsonPath("$.code").value("EVENT_NOT_PENDING"));
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = { true, false })
	void anApprovedEventCanBeCancelledBeforeAndAfterItStarts(boolean started) throws Exception {
		long id = createEvent(EventStatus.APPROVED, started ? YESTERDAY : TOMORROW);

		review(id, "cancel", "").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));

		assertThat(savedStatus(id)).isEqualTo(EventStatus.CANCELLED);
	}

	@ParameterizedTest
	@EnumSource(value = EventStatus.class, names = "APPROVED", mode = EnumSource.Mode.EXCLUDE)
	void onlyApprovedEventsCanBeCancelled(EventStatus status) throws Exception {
		review(createEvent(status, TOMORROW), "cancel", "").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("EVENT_NOT_APPROVED"));
	}

	@ParameterizedTest
	@EnumSource(value = EventStatus.class, names = "REJECTED", mode = EnumSource.Mode.EXCLUDE)
	void onlyRejectedEventsCanBeResubmitted(EventStatus status) throws Exception {
		resubmit(createEvent(status, TOMORROW), organizer).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("EVENT_NOT_REJECTED"));
	}

	@Test
	void anEventWhoseStartTimeHasPassedCannotBeResubmitted() throws Exception {
		resubmit(createEvent(EventStatus.REJECTED, YESTERDAY), organizer).andExpect(status().isBadRequest());
	}

	@Test
	void anotherOrganizerCannotResubmit() throws Exception {
		Cookie other = loginCookie(createUser("other@example.test", "Other", "ORGANIZER"));

		resubmit(createEvent(EventStatus.REJECTED, TOMORROW), other).andExpect(status().isNotFound());
	}

	@ParameterizedTest
	@ValueSource(strings = { "approve", "reject", "cancel" })
	void onlyAdminsCanReview(String action) throws Exception {
		long id = createEvent("cancel".equals(action) ? EventStatus.APPROVED : EventStatus.PENDING, TOMORROW);
		String body = "{\"version\":0,\"reason\":\"Reason\"}";

		send(post("/api/admin/events/" + id + "/" + action), organizer, body).andExpect(status().isForbidden());
		mvc.perform(get("/api/admin/events").cookie(organizer)).andExpect(status().isForbidden());
		mvc.perform(get("/api/admin/events")).andExpect(status().isUnauthorized());
		review(999_999_999L, action, body).andExpect(status().isNotFound());
	}

	private long createEvent(EventStatus status, Instant startsAt) {
		Event event = events.saveAndFlush(
				new Event(organizerId, "Concert", "Live music", "Town Hall", startsAt, "unused.png", Instant.now()));
		jdbc.update("UPDATE events SET status = ? WHERE id = ?", status.name(), event.getId());
		jdbc.update("INSERT INTO sections (event_id, name, row_count, seats_per_row, price) VALUES (?, 'VIP', 1, 1, 10)",
				event.getId());
		entityManager.clear();
		return event.getId();
	}

	/** Reads the status from MySQL again, to be sure that the change was saved. */
	private EventStatus savedStatus(long id) {
		entityManager.flush();
		entityManager.clear();
		return events.findById(id).orElseThrow().getStatus();
	}

	private long createUser(String email, String fullName, String role) {
		jdbc.update("""
				INSERT INTO users (email, password_hash, full_name, role, status, created_at)
				VALUES (?, 'unused', ?, ?, 'ACTIVE', NOW())""", email, fullName, role);
		return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
	}

	private Cookie loginCookie(long userId) {
		return new Cookie("seatlock_token", jwtService.createToken(userId));
	}

	private ResultActions review(long id, String action, String body) throws Exception {
		return send(post("/api/admin/events/" + id + "/" + action), admin, body);
	}

	private ResultActions resubmit(long id, Cookie user) throws Exception {
		return send(post("/api/organizer/events/" + id + "/resubmit"), user, "");
	}

	private ResultActions send(MockHttpServletRequestBuilder request, Cookie user, String json) throws Exception {
		return mvc.perform(request.cookie(user, new Cookie("XSRF-TOKEN", "test-token"))
				.header("X-XSRF-TOKEN", "test-token").contentType(MediaType.APPLICATION_JSON).content(json));
	}

}
