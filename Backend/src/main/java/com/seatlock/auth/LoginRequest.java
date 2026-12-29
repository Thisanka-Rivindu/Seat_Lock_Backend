package com.seatlock.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

record LoginRequest(
		@NotBlank(message = "Enter your email address.") String email,
		@NotNull(message = "Enter your password.") String password) {
}
