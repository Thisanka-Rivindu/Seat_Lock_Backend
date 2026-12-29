package com.seatlock.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.seatlock.common.security.JwtService;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;

/** Each test runs in a transaction that is undone at the end, and its images are deleted. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrganizerEventApiTests {

	private static final String URL = "/api/organizer/events";

	private static final byte[] PNG = HexFormat.of().parseHex("89504e470d0a1a0a00000000");

	private static final byte[] JPEG = HexFormat.of().parseHex("ffd8ffe000104a4649460001");

	private static final String VIP = """
			{"name":"VIP","rows":5,"seatsPerRow":10,"price":2500.50}""";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JwtService jwtService;

	@Autowired
	private EntityManager entityManager;

	private Cookie organizer;

	@BeforeEach
	void createOrganizer() {
		organizer = loginAs("organizer@example.test", "ORGANIZER");
	}

	@Test
	void anOrganizerCreatesAnEventThatWaitsForApproval() throws Exception {
		create(event("2099-05-01T19:00", VIP))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.title").value("Concert"))
				.andExpect(jsonPath("$.description").value("Live music"))
				.andExpect(jsonPath("$.venue").value("Town Hall"))
				.andExpect(jsonPath("$.startsAt").value("2099-05-01T19:00:00+05:30"))
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.sections[0].name").value("VIP"));

		assertThat(jdbc.queryForObject("SELECT CAST(starts_at AS CHAR) FROM events", String.class))
				.startsWith("2099-05-01 13:30:00");
	}

	@Test
	void fiveRowsOfTenSeatsMakeExactlyFiftySeatsAtTheSectionPrice() throws Exception {
		long id = createdId(event("2099-05-01T19:00", VIP));

		assertThat(countSeats(id)).isEqualTo(50);
		assertThat(jdbc.queryForObject("""
				SELECT COUNT(DISTINCT row_no, seat_no) FROM seats
				WHERE row_no BETWEEN 1 AND 5 AND seat_no BETWEEN 1 AND 10""", Integer.class)).isEqualTo(50);
		assertThat(jdbc.queryForObject("SELECT price FROM sections", BigDecimal.class)).isEqualByComparingTo("2500.50");
	}

	@Test
	void anEventCanHaveAtMostFiveThousandSeats() throws Exception {
		String big = """
				{"name":"Big","rows":50,"seatsPerRow":99,"price":100}""";

		assertThat(countSeats(createdId(event("2099-05-01T19:00", VIP + "," + big)))).isEqualTo(5000);
		create(event("2099-05-01T19:00", VIP + "," + big.replace("99", "100")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value(containsString("5,000")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "2020-05-01T19:00", "2099-05-01T19:00Z", "2099-05-01T19:00+05:30", "tomorrow" })
	void aWrongStartTimeIsRefused(String startsAt) throws Exception {
		create(event(startsAt, VIP)).andExpect(status().isBadRequest());
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"",
			"null",
			"{}",
			"{\"name\":\" \",\"rows\":5,\"seatsPerRow\":10,\"price\":100}",
			"{\"name\":\"A\",\"rows\":0,\"seatsPerRow\":10,\"price\":100}",
			"{\"name\":\"A\",\"rows\":5,\"seatsPerRow\":-1,\"price\":100}",
			"{\"name\":\"A\",\"rows\":5,\"seatsPerRow\":10,\"price\":0}",
			"{\"name\":\"A\",\"rows\":5,\"seatsPerRow\":10,\"price\":1.999}",
			"{\"name\":\"A\",\"rows\":1,\"seatsPerRow\":1,\"price\":1},{\"name\":\"a \",\"rows\":1,\"seatsPerRow\":1,\"price\":1}" })
	void wrongSectionsAreRefused(String sections) throws Exception {
		create(event("2099-05-01T19:00", sections))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void detailsAndARealImageAreNeeded() throws Exception {
		String event = event("2099-05-01T19:00", VIP);

		create(event.replace("Concert", " ")).andExpect(status().isBadRequest());
		create("{}").andExpect(status().isBadRequest());
		mvc.perform(as(organizer, multipart(URL).file(json(event)))).andExpect(status().isBadRequest());
		mvc.perform(as(organizer, multipart(URL).file(json(event)).file(image("text".getBytes(StandardCharsets.UTF_8)))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_IMAGE"));
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM events", Integer.class)).isZero();
	}

	@ParameterizedTest
	@EnumSource(value = EventStatus.class, names = { "PENDING", "REJECTED" })
	void everythingCanChangeBeforeApproval(EventStatus status) throws Exception {
		long id = createdId(event("2099-05-01T19:00", VIP));
		setStatus(id, status);

		update(id, """
				{"title":"New title","description":"New text","venue":"New venue","startsAt":"2099-06-01T20:00",
				 "sections":[{"name":"VIP","rows":2,"seatsPerRow":3,"price":10},
				             {"name":"Back","rows":1,"seatsPerRow":4,"price":5}]}""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value(status.name()));

		read(id).andExpect(jsonPath("$.title").value("New title"))
				.andExpect(jsonPath("$.description").value("New text"))
				.andExpect(jsonPath("$.venue").value("New venue"))
				.andExpect(jsonPath("$.startsAt").value("2099-06-01T20:00:00+05:30"))
				.andExpect(jsonPath("$.sections[*].name", contains("VIP", "Back")));
		assertThat(countSeats(id)).isEqualTo(10);
	}

	@Test
	void fieldsThatAreNotSentStayTheSame() throws Exception {
		long id = createdId(event("2099-05-01T19:00", VIP));

		update(id, "{\"title\":\"New title\"}").andExpect(status().isOk());

		read(id).andExpect(jsonPath("$.title").value("New title"))
				.andExpect(jsonPath("$.venue").value("Town Hall"))
				.andExpect(jsonPath("$.sections[0].rows").value(5));
		assertThat(countSeats(id)).isEqualTo(50);
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"title\":\" \"}", "{\"sections\":[]}", "{\"startsAt\":\"2020-05-01T19:00\"}" })
	void wrongChangesAreRefused(String change) throws Exception {
		update(createdId(event("2099-05-01T19:00", VIP)), change).andExpect(status().isBadRequest());
	}

	@Test
	void theVersionGoesUpEvenIfOnlySectionsChange() throws Exception {
		long id = createdId(event("2099-05-01T19:00", VIP));
		long before = version(id);

		update(id, "{\"sections\":[" + VIP + "]}").andExpect(status().isOk());

		assertThat(version(id)).isEqualTo(before + 1);
	}

	@ParameterizedTest
	@ValueSource(strings = { "\"title\":\"New\"", "\"venue\":\"New\"", "\"startsAt\":\"2099-06-01T20:00\"",
			"\"sections\":[{\"name\":\"A\",\"rows\":1,\"seatsPerRow\":1,\"price\":1}]" })
	void afterApprovalOtherDetailsAreFixed(String change) throws Exception {
		long id = createdId(event("2099-05-01T19:00", VIP));
		setStatus(id, EventStatus.APPROVED);

		update(id, "{\"description\":\"New text\"," + change + "}")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("EVENT_ALREADY_APPROVED"));

		read(id).andExpect(jsonPath("$.description").value("Live music"));
		assertThat(countSeats(id)).isEqualTo(50);
	}

	@Test
	void afterApprovalTheDescriptionAndImageCanChange() throws Exception {
		long id = createdId(event("2099-05-01T19:00", VIP));
		setStatus(id, EventStatus.APPROVED);

		update(id, "{\"description\":\"New text\"}").andExpect(status().isOk());
		replaceImage(id, organizer).andExpect(status().isOk());

		read(id).andExpect(jsonPath("$.description").value("New text"))
				.andExpect(jsonPath("$.imageUrl").value(containsString(".jpg")))
				.andExpect(jsonPath("$.status").value("APPROVED"));
	}

	@Test
	void aCancelledEventCannotChange() throws Exception {
		long id = createdId(event("2099-05-01T19:00", VIP));
		setStatus(id, EventStatus.CANCELLED);

		update(id, "{\"description\":\"New text\"}").andExpect(status().isConflict());
		replaceImage(id, organizer).andExpect(status().isConflict());
	}

	@Test
	void anOrganizerCannotSeeOrChangeEventsOfAnother() throws Exception {
		long id = createdId(event("2099-05-01T19:00", VIP));
		Cookie other = loginAs("other@example.test", "ORGANIZER");

		mvc.perform(as(other, get(URL))).andExpect(jsonPath("$.totalItems").value(0));
		mvc.perform(as(other, get(URL + "/" + id))).andExpect(status().isNotFound());
		mvc.perform(as(other, patch(URL + "/" + id)).contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isNotFound());
		replaceImage(id, other).andExpect(status().isNotFound());
	}

	@Test
	void anOrganizerSeesTheirOwnEventsWithTheRejectionReason() throws Exception {
		long id = createdId(event("2099-05-01T19:00", VIP));
		setStatus(id, EventStatus.REJECTED);
		jdbc.update("UPDATE events SET rejection_reason = 'Wrong venue' WHERE id = ?", id);

		mvc.perform(as(organizer, get(URL)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items[0].title").value("Concert"))
				.andExpect(jsonPath("$.items[0].status").value("REJECTED"))
				.andExpect(jsonPath("$.items[0].rejectionReason").value("Wrong venue"));
	}

	@Test
	void everyoneCanOpenAnImage() throws Exception {
		String imageUrl = JsonPath.read(create(event("2099-05-01T19:00", VIP)).andReturn().getResponse()
				.getContentAsString(), "$.imageUrl");

		mvc.perform(get(imageUrl)).andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.IMAGE_PNG))
				.andExpect(content().bytes(PNG));
		mvc.perform(get("/api/images/unknown.png")).andExpect(status().isNotFound());
	}

	@ParameterizedTest
	@CsvSource({ "CUSTOMER", "ADMIN" })
	void otherRolesAndVisitorsAreRefused(String role) throws Exception {
		Cookie user = loginAs("user@example.test", role);

		mvc.perform(as(user, get(URL))).andExpect(status().isForbidden());
		mvc.perform(as(user, multipart(URL).file(json(event("2099-05-01T19:00", VIP))).file(image(PNG))))
				.andExpect(status().isForbidden());
		mvc.perform(get(URL)).andExpect(status().isUnauthorized());
	}

	private static String event(String startsAt, String sections) {
		return """
				{"title":" Concert ","description":"Live music","venue":"Town Hall","startsAt":"%s","sections":[%s]}"""
				.formatted(startsAt, sections);
	}

	private ResultActions create(String event) throws Exception {
		return mvc.perform(as(organizer, multipart(URL).file(json(event)).file(image(PNG))));
	}

	private long createdId(String event) throws Exception {
		String answer = create(event).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return JsonPath.<Integer>read(answer, "$.id");
	}

	private ResultActions update(long id, String change) throws Exception {
		return mvc.perform(as(organizer, patch(URL + "/" + id)).contentType(MediaType.APPLICATION_JSON).content(change));
	}

	private ResultActions replaceImage(long id, Cookie user) throws Exception {
		return mvc.perform(as(user, multipart(HttpMethod.PUT, URL + "/" + id + "/image").file(image(JPEG))));
	}

	/** Reads the event from MySQL again, to be sure that the change was saved. */
	private ResultActions read(long id) throws Exception {
		entityManager.flush();
		entityManager.clear();
		return mvc.perform(as(organizer, get(URL + "/" + id))).andExpect(status().isOk());
	}

	private int countSeats(long eventId) {
		return jdbc.queryForObject("""
				SELECT COUNT(*) FROM seats JOIN sections ON sections.id = seats.section_id
				WHERE sections.event_id = ?""", Integer.class, eventId);
	}

	private long version(long id) {
		entityManager.flush();
		return jdbc.queryForObject("SELECT version FROM events WHERE id = ?", Long.class, id);
	}

	private void setStatus(long id, EventStatus status) {
		entityManager.flush();
		jdbc.update("UPDATE events SET status = ? WHERE id = ?", status.name(), id);
		entityManager.clear();
	}

	/** Uses SQL, because the event module cannot use the classes of the auth module. */
	private Cookie loginAs(String email, String role) {
		jdbc.update("""
				INSERT INTO users (email, password_hash, full_name, role, status, created_at)
				VALUES (?, 'unused', 'Test User', ?, 'ACTIVE', NOW())""", email, role);
		Long id = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
		return new Cookie("seatlock_token", jwtService.createToken(id));
	}

	private static <B extends AbstractMockHttpServletRequestBuilder<B>> B as(Cookie login, B request) {
		return request.cookie(login, new Cookie("XSRF-TOKEN", "test-token")).header("X-XSRF-TOKEN", "test-token");
	}

	private static MockMultipartFile json(String event) {
		return new MockMultipartFile("event", "", "application/json", event.getBytes(StandardCharsets.UTF_8));
	}

	private static MockMultipartFile image(byte[] content) {
		return new MockMultipartFile("image", "photo.png", "image/png", content);
	}

}
