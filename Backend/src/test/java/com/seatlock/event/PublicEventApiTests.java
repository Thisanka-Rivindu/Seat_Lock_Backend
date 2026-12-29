package com.seatlock.event;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

/** All requests here are from a visitor. Each test runs in a transaction that is undone at the end. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PublicEventApiTests {

	private static final Duration ONE_DAY = Duration.ofDays(1);

	@Autowired
	private MockMvc mvc;

	@Autowired
	private EventRepository events;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private EntityManager entityManager;

	private long organizerId;

	@BeforeEach
	void createOrganizer() {
		jdbc.update("""
				INSERT INTO users (email, password_hash, full_name, role, status, created_at)
				VALUES ('organizer@example.test', 'unused', 'Olivia', 'ORGANIZER', 'ACTIVE', NOW())""");
		organizerId = jdbc.queryForObject("SELECT id FROM users WHERE email = 'organizer@example.test'", Long.class);
	}

	@Test
	void theListShowsOnlyApprovedEventsThatHaveNotStartedNextOneFirst() throws Exception {
		createEvent("Later", EventStatus.APPROVED, ONE_DAY.multipliedBy(2));
		createEvent("Sooner", EventStatus.APPROVED, ONE_DAY);
		createEvent("Started", EventStatus.APPROVED, Duration.ofMinutes(-1));
		createEvent("Pending", EventStatus.PENDING, ONE_DAY);
		createEvent("Rejected", EventStatus.REJECTED, ONE_DAY);
		createEvent("Cancelled", EventStatus.CANCELLED, ONE_DAY);

		search("").andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].title", contains("Sooner", "Later")))
				.andExpect(jsonPath("$.items[0].venue").value("Town Hall"))
				.andExpect(jsonPath("$.items[0].imageUrl").value("/api/images/unused.png"));
	}

	@Test
	void aVisitorSearchesByPartOfTheTitle() throws Exception {
		createEvent("Summer Jazz Night", EventStatus.APPROVED, ONE_DAY);
		createEvent("Rock Show", EventStatus.APPROVED, ONE_DAY);
		createEvent("Secret Jazz", EventStatus.PENDING, ONE_DAY);

		search(" jazz ").andExpect(jsonPath("$.items[*].title", contains("Summer Jazz Night")));
		search("%").andExpect(jsonPath("$.items", hasSize(0)));
	}

	@Test
	void theListComesInPagesOfTwenty() throws Exception {
		for (int i = 0; i < 21; i++) {
			createEvent("Event", EventStatus.APPROVED, ONE_DAY);
		}

		search("").andExpect(jsonPath("$.items", hasSize(20))).andExpect(jsonPath("$.totalItems").value(21));
		mvc.perform(get("/api/events?page=1")).andExpect(jsonPath("$.items", hasSize(1)));
	}

	@Test
	void theEventPageShowsEachSectionWithItsPrice() throws Exception {
		long id = createEvent("Concert", EventStatus.APPROVED, ONE_DAY);

		open(id).andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Concert"))
				.andExpect(jsonPath("$.description").value("Live music"))
				.andExpect(jsonPath("$.onSale").value(true))
				.andExpect(jsonPath("$.sections[*].name", contains("VIP", "Back")))
				.andExpect(jsonPath("$.sections[0].price").value(2500.5))
				.andExpect(jsonPath("$.version").doesNotExist());
	}

	@Test
	void anEventThatHasStartedIsNotOnSale() throws Exception {
		open(createEvent("Concert", EventStatus.APPROVED, Duration.ofMinutes(-1)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.onSale").value(false));
	}

	@ParameterizedTest
	@EnumSource(value = EventStatus.class, names = "APPROVED", mode = EnumSource.Mode.EXCLUDE)
	void anEventThatIsNotApprovedIsNotFound(EventStatus status) throws Exception {
		open(createEvent("Hidden", status, ONE_DAY)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("EVENT_NOT_FOUND"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "/api/events/abc", "/api/events?page=-1" })
	void wrongAddressesAreRefused(String url) throws Exception {
		mvc.perform(get(url)).andExpect(status().isBadRequest());
	}

	private ResultActions search(String title) throws Exception {
		return mvc.perform(get("/api/events").param("title", title));
	}

	private ResultActions open(long id) throws Exception {
		return mvc.perform(get("/api/events/" + id));
	}

	private long createEvent(String title, EventStatus status, Duration startsIn) {
		Instant now = Instant.now();
		Event event = events.saveAndFlush(
				new Event(organizerId, title, "Live music", "Town Hall", now.plus(startsIn), "unused.png", now));
		jdbc.update("UPDATE events SET status = ? WHERE id = ?", status.name(), event.getId());
		jdbc.update("""
				INSERT INTO sections (event_id, name, row_count, seats_per_row, price)
				VALUES (?, 'VIP', 1, 1, 2500.50), (?, 'Back', 1, 1, 100)""", event.getId(), event.getId());
		entityManager.clear();
		return event.getId();
	}

}
