package com.seatlock.event;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

/** Everything an organizer sees about one of their own events. */
record OrganizerEventResponse(Long id, String title, String description, String venue, OffsetDateTime startsAt,
		String imageUrl, EventStatus status, String rejectionReason, List<SectionResponse> sections) {

	static OrganizerEventResponse from(Event event, List<Section> sections, ZoneId timeZone) {
		return new OrganizerEventResponse(event.getId(), event.getTitle(), event.getDescription(), event.getVenue(),
				event.getStartsAt().atZone(timeZone).toOffsetDateTime(), "/api/images/" + event.getImageFilename(),
				event.getStatus(), event.getRejectionReason(), sections.stream().map(SectionResponse::from).toList());
	}

}
