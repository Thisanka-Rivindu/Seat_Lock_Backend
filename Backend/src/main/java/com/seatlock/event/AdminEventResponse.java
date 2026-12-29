package com.seatlock.event;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import com.seatlock.auth.UserInfo;

/** Everything an admin needs to review an event. The version is sent back when approving or rejecting. */
record AdminEventResponse(Long id, long version, String title, String description, String venue,
		OffsetDateTime startsAt, String imageUrl, EventStatus status, String rejectionReason, String organizerName,
		String organizerEmail, List<SectionResponse> sections) {

	static AdminEventResponse from(Event event, List<Section> sections, UserInfo organizer, ZoneId timeZone) {
		return new AdminEventResponse(event.getId(), event.getVersion(), event.getTitle(), event.getDescription(),
				event.getVenue(), event.getStartsAt().atZone(timeZone).toOffsetDateTime(),
				"/api/images/" + event.getImageFilename(), event.getStatus(), event.getRejectionReason(),
				organizer.fullName(), organizer.email(), sections.stream().map(SectionResponse::from).toList());
	}

}
