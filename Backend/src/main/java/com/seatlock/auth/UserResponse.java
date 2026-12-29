package com.seatlock.auth;

/** What the browser may see about a user. Never includes the password hash. */
record UserResponse(Long id, String email, String fullName, Role role) {

	static UserResponse from(User user) {
		return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole());
	}

}
