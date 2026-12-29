package com.seatlock.event;

import java.time.OffsetDateTime;
import java.time.ZoneId;

/** One line in the organizer's list of events. */
record OrganizerEventSummary(Long id, String title, String venue, OffsetDateTime startsAt, String imageUrl,
		EventStatus status, String rejectionReason) {

	static OrganizerEventSummary from(Event event, ZoneId timeZone) {
		return new OrganizerEventSummary(event.getId(), event.getTitle(), event.getVenue(),
				event.getStartsAt().atZone(timeZone).toOffsetDateTime(), "/api/images/" + event.getImageFilename(),
				event.getStatus(), event.getRejectionReason());
	}

}
