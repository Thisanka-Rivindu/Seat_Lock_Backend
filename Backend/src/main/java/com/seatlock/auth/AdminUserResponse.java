package com.seatlock.auth;

import java.time.Instant;

/** What an admin may see about a user. */
record AdminUserResponse(Long id, String email, String fullName, Role role, UserStatus status, Instant createdAt) {

	static AdminUserResponse from(User user) {
		return new AdminUserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole(),
				user.getStatus(), user.getCreatedAt());
	}

}
