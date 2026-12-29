package com.seatlock.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class JwtServiceTests {

	private static final Instant NOW = Instant.parse("2030-01-01T10:00:00Z");

	private static final String SECRET = "a".repeat(32);

	private final String token = service(SECRET, NOW).createToken(42);

	@Test
	void aTokenWorksForEightHours() {
		Instant end = NOW.plus(Duration.ofHours(8));

		assertThat(service(SECRET, end.minusSeconds(1)).readUserId(token)).contains(42L);
		assertThat(service(SECRET, end.plusSeconds(1)).readUserId(token)).isEmpty();
	}

	@Test
	void aTokenSignedWithAnotherSecretIsRefused() {
		assertThat(service("b".repeat(32), NOW).readUserId(token)).isEmpty();
	}

	@Test
	void textThatIsNotATokenIsRefused() {
		assertThat(service(SECRET, NOW).readUserId("hello")).isEmpty();
		assertThat(service(SECRET, NOW).readUserId("")).isEmpty();
	}

	@Test
	void aShortSecretStopsTheApp() {
		assertThatThrownBy(() -> service("short", NOW)).hasMessageContaining("JWT_SECRET");
	}

	private static JwtService service(String secret, Instant now) {
		return new JwtService(secret, Clock.fixed(now, ZoneOffset.UTC));
	}

}
