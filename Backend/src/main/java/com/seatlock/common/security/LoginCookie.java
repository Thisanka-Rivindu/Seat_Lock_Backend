package com.seatlock.common.security;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** The cookie that keeps the login token. JavaScript cannot read it. */
public final class LoginCookie {

	public static final String NAME = "seatlock_token";

	private LoginCookie() {
	}

	public static void set(HttpServletRequest request, HttpServletResponse response, String token) {
		write(request, response, token, JwtService.LIFETIME);
	}

	public static void clear(HttpServletRequest request, HttpServletResponse response) {
		write(request, response, "", Duration.ZERO);
	}

	private static void write(HttpServletRequest request, HttpServletResponse response, String value,
			Duration maxAge) {
		ResponseCookie cookie = ResponseCookie.from(NAME, value)
				.httpOnly(true)
				.secure(request.isSecure())
				.sameSite("Lax")
				.path("/")
				.maxAge(maxAge)
				.build();
		response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
	}

}
