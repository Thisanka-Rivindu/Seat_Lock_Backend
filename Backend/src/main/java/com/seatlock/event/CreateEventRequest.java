package com.seatlock.event;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** startsAt has no time zone, for example 2030-05-01T19:00. It is read in the time zone of the system. */
record CreateEventRequest(
		@NotBlank(message = "Enter a title.")
		@Size(max = 150, message = "The title can have at most 150 characters.")
		String title,

		@NotBlank(message = "Enter a description.")
		@Size(max = 5000, message = "The description can have at most 5000 characters.")
		String description,

		@NotBlank(message = "Enter a venue.")
		@Size(max = 200, message = "The venue can have at most 200 characters.")
		String venue,

		@NotNull(message = "Enter a start date and time.")
		@JsonFormat(lenient = OptBoolean.FALSE)
		LocalDateTime startsAt,

		@NotEmpty(message = "Add at least one section.")
		List<@NotNull(message = "A section is empty.") @Valid SectionRequest> sections) {

	CreateEventRequest {
		title = title == null ? null : title.strip();
		description = description == null ? null : description.strip();
		venue = venue == null ? null : venue.strip();
	}

}
