package com.seatlock.event;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A field that is not sent stays the same. If sections are sent, they replace all the old ones. */
record UpdateEventRequest(
		@Size(min = 1, max = 150, message = "The title must have 1 to 150 characters.")
		String title,

		@Size(min = 1, max = 5000, message = "The description must have 1 to 5000 characters.")
		String description,

		@Size(min = 1, max = 200, message = "The venue must have 1 to 200 characters.")
		String venue,

		@JsonFormat(lenient = OptBoolean.FALSE)
		LocalDateTime startsAt,

		@Size(min = 1, message = "Add at least one section.")
		List<@NotNull(message = "A section is empty.") @Valid SectionRequest> sections) {

	UpdateEventRequest {
		title = title == null ? null : title.strip();
		description = description == null ? null : description.strip();
		venue = venue == null ? null : venue.strip();
	}

	/** True if it changes something that is fixed after approval (rule 12). */
	boolean changesMoreThanDescription() {
		return title != null || venue != null || startsAt != null || sections != null;
	}

}
