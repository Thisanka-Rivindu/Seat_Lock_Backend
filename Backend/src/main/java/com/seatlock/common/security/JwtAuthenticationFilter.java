package com.seatlock.common.security;

import java.io.IOException;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Finds out who sent the request. The user is loaded from MySQL every time, so blocking and role
 * changes work from the next request. It is not a bean, because Spring Boot would then run it twice.
 */
class JwtAuthenticationFilter extends OncePerRequestFilter {

	private final JwtService jwtService;

	private final CurrentUserLoader userLoader;

	private final ErrorWriter errorWriter;

	JwtAuthenticationFilter(JwtService jwtService, CurrentUserLoader userLoader, ErrorWriter errorWriter) {
		this.jwtService = jwtService;
		this.userLoader = userLoader;
		this.errorWriter = errorWriter;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Optional<CurrentUser> user = Optional.ofNullable(WebUtils.getCookie(request, LoginCookie.NAME))
				.map(Cookie::getValue)
				.flatMap(jwtService::readUserId)
				.flatMap(userLoader::loadCurrentUser);

		if (user.isPresent() && user.get().blocked()) {
			LoginCookie.clear(request, response);
			errorWriter.write(response, HttpStatus.UNAUTHORIZED, "ACCOUNT_BLOCKED", "Your account is blocked.");
			return;
		}
		user.ifPresent(JwtAuthenticationFilter::logIn);
		chain.doFilter(request, response);
	}

	private static void logIn(CurrentUser user) {
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null,
				AuthorityUtils.createAuthorityList("ROLE_" + user.role())));
		SecurityContextHolder.setContext(context);
	}

}
