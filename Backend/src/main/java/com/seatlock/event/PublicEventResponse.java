package com.seatlock.event;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

/** The public event page. onSale is false once the event has started (rule 19). */
record PublicEventResponse(Long id, String title, String description, String venue, OffsetDateTime startsAt,
		String imageUrl, boolean onSale, List<SectionResponse> sections) {

	static PublicEventResponse from(Event event, List<Section> sections, boolean onSale, ZoneId timeZone) {
		return new PublicEventResponse(event.getId(), event.getTitle(), event.getDescription(), event.getVenue(),
				event.getStartsAt().atZone(timeZone).toOffsetDateTime(), "/api/images/" + event.getImageFilename(),
				onSale, sections.stream().map(SectionResponse::from).toList());
	}

}
