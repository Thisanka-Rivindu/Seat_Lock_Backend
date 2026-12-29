package com.seatlock.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** Rule 3. Each test runs in a transaction that is undone at the end. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FirstAdminCreatorTests {

	private static final Instant NOW = Instant.parse("2030-01-01T10:00:00Z");

	@Autowired
	private UserRepository users;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void startWithNoUsers() {
		users.deleteAllInBatch();
	}

	@Test
	void createsAnActiveAdminFromTheSettings() {
		start("  Boss@Example.test ", "some-password");

		assertThat(users.findAll()).singleElement().satisfies(admin -> {
			assertThat(admin.getEmail()).isEqualTo("boss@example.test");
			assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
			assertThat(admin.getStatus()).isEqualTo(UserStatus.ACTIVE);
			assertThat(admin.getPasswordHash()).isNotEqualTo("some-password");
			assertThat(passwordEncoder.matches("some-password", admin.getPasswordHash())).isTrue();
		});
	}

	@Test
	void savesTimesInUtc() {
		start("boss@example.test", "some-password");

		assertThat(jdbc.queryForObject("SELECT CAST(created_at AS CHAR) FROM users", String.class))
				.startsWith("2030-01-01 10:00:00");
	}

	@Test
	void startingAgainDoesNotCreateASecondAdmin() {
		start("boss@example.test", "some-password");
		start("boss@example.test", "some-password");
		start("other@example.test", "some-password");

		assertThat(users.findAll()).extracting(User::getEmail).containsExactly("boss@example.test");
	}

	@Test
	void settingsAreNotNeededWhenAnAdminExists() {
		start("boss@example.test", "some-password");
		start("", "");

		assertThat(users.count()).isEqualTo(1);
	}

	@Test
	void stopsWhenASettingIsMissing() {
		assertThatThrownBy(() -> start("", "some-password")).hasMessageContaining("ADMIN_EMAIL");
		assertThatThrownBy(() -> start("boss@example.test", " ")).hasMessageContaining("ADMIN_PASSWORD");

		assertThat(users.count()).isZero();
	}

	@Test
	void stopsWhenTheEmailBelongsToACustomer() {
		users.saveAndFlush(new User("boss@example.test", "hash", "A Customer", Role.CUSTOMER, NOW));

		assertThatThrownBy(() -> start("BOSS@example.test", "some-password"))
				.hasMessageContaining("belongs to a user who is not an admin");

		assertThat(users.findAll()).singleElement().extracting(User::getRole).isEqualTo(Role.CUSTOMER);
	}

	private void start(String email, String password) {
		new FirstAdminCreator(users, passwordEncoder, Clock.fixed(NOW, ZoneOffset.UTC), email, password).run(null);
	}

}
