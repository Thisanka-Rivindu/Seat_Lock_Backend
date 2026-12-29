package com.seatlock.auth;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Runs at every startup. If there is no admin, creates one from ADMIN_EMAIL and ADMIN_PASSWORD.
 * An exception here stops the app.
 */
@Component
class FirstAdminCreator implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(FirstAdminCreator.class);

	private final UserRepository users;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;
	private final String adminEmail;
	private final String adminPassword;

	FirstAdminCreator(UserRepository users, PasswordEncoder passwordEncoder, Clock clock,
			@Value("${app.admin.email}") String adminEmail, @Value("${app.admin.password}") String adminPassword) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
		this.adminEmail = adminEmail;
		this.adminPassword = adminPassword;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (users.existsByRole(Role.ADMIN)) {
			return;
		}
		if (adminEmail.isBlank() || adminPassword.isBlank()) {
			throw new IllegalStateException(
					"There is no admin yet. Set the environment variables ADMIN_EMAIL and ADMIN_PASSWORD, then start again.");
		}
		if (users.existsByEmail(User.normalizeEmail(adminEmail))) {
			throw new IllegalStateException(
					"Cannot create the first admin: ADMIN_EMAIL belongs to a user who is not an admin. Use another email.");
		}
		users.save(new User(adminEmail, passwordEncoder.encode(adminPassword), "Admin", Role.ADMIN, clock.instant()));
		log.info("Created the first admin from ADMIN_EMAIL");
	}

}
