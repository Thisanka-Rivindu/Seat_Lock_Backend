package com.seatlock.event;

import java.time.OffsetDateTime;
import java.time.ZoneId;

import com.seatlock.auth.UserInfo;

/** One line in the admin's list of events. */
record AdminEventSummary(Long id, String title, String venue, OffsetDateTime startsAt, EventStatus status,
		String organizerName) {

	static AdminEventSummary from(Event event, UserInfo organizer, ZoneId timeZone) {
		return new AdminEventSummary(event.getId(), event.getTitle(), event.getVenue(),
				event.getStartsAt().atZone(timeZone).toOffsetDateTime(), event.getStatus(), organizer.fullName());
	}

}
