package com.seatlock.common;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class CommonConfig {

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

	/** The one time zone for all times that people type and see. */
	@Bean
	ZoneId appTimeZone(@Value("${app.time-zone}") String timeZone) {
		return ZoneId.of(timeZone);
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

}
