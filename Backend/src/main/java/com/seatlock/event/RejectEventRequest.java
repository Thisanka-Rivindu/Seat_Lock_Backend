package com.seatlock.event;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record RejectEventRequest(
		@NotNull(message = "The event version is missing.")
		Long version,

		@NotBlank(message = "Enter a reason for the rejection.")
		@Size(max = 500, message = "The reason can have at most 500 characters.")
		String reason) {

	RejectEventRequest {
		reason = reason == null ? null : reason.strip();
	}

}
