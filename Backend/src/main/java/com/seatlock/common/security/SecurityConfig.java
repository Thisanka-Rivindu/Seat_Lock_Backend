package com.seatlock.common.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.csrf.CsrfException;

import jakarta.servlet.DispatcherType;

@Configuration
class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService, CurrentUserLoader userLoader,
			ErrorWriter errorWriter) throws Exception {
		return http
				.authorizeHttpRequests(requests -> requests
						.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
						.requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login", "/api/auth/logout")
						.permitAll()
						.requestMatchers(HttpMethod.GET, "/api/events", "/api/events/*", "/api/images/*").permitAll()
						.requestMatchers("/api/admin/**").hasRole("ADMIN")
						.requestMatchers("/api/organizer/**").hasRole("ORGANIZER")
						.anyRequest().authenticated())
				// Cookie XSRF-TOKEN must be sent back in the header X-XSRF-TOKEN
				.csrf(csrf -> csrf.spa()
						// Every request counts as a new login here, which would replace the token each time
						.sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy()))
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.formLogin(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.requestCache(AbstractHttpConfigurer::disable)
				.addFilterBefore(new JwtAuthenticationFilter(jwtService, userLoader, errorWriter),
						UsernamePasswordAuthenticationFilter.class)
				.exceptionHandling(errors -> errors
						.authenticationEntryPoint((request, response, ex) -> errorWriter.write(response,
								HttpStatus.UNAUTHORIZED, "NOT_LOGGED_IN", "Please log in first."))
						.accessDeniedHandler((request, response, ex) -> {
							if (ex instanceof CsrfException) {
								errorWriter.write(response, HttpStatus.FORBIDDEN, "CSRF_TOKEN_INVALID",
										"The CSRF token is missing or wrong. Refresh the page and try again.");
							}
							else {
								errorWriter.write(response, HttpStatus.FORBIDDEN, "ACCESS_DENIED",
										"You do not have access to this.");
							}
						}))
				.build();
	}

}
