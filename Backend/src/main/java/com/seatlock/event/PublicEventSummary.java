package com.seatlock.event;

import java.time.OffsetDateTime;
import java.time.ZoneId;

/** One event in the public list. */
record PublicEventSummary(Long id, String title, String venue, OffsetDateTime startsAt, String imageUrl) {

	static PublicEventSummary from(Event event, ZoneId timeZone) {
		return new PublicEventSummary(event.getId(), event.getTitle(), event.getVenue(),
				event.getStartsAt().atZone(timeZone).toOffsetDateTime(), "/api/images/" + event.getImageFilename());
	}

}
