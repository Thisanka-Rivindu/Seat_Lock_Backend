package com.seatlock.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** There is no role here on purpose: registration creates customers only (rule 1). */
record RegisterRequest(
		@NotBlank(message = "Enter your email address.")
		@Email(message = "Enter a valid email address.")
		@Size(max = 255, message = "The email address is too long.")
		String email,

		@NotNull(message = "Enter a password.")
		@Size(min = 8, message = "The password must have at least 8 characters.")
		String password,

		@NotBlank(message = "Enter your full name.")
		@Size(max = 100, message = "The full name can have at most 100 characters.")
		String fullName) {

	RegisterRequest {
		email = email == null ? null : User.normalizeEmail(email);
		fullName = fullName == null ? null : fullName.strip();
	}

}
