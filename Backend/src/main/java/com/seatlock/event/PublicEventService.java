package com.seatlock.event;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seatlock.common.PageResponse;

/** What everyone can see. Only approved events are public (rules 7 and 13). */
@Service
class PublicEventService {

	private final EventRepository events;

	private final SectionRepository sections;

	private final Clock clock;

	private final ZoneId timeZone;

	PublicEventService(EventRepository events, SectionRepository sections, Clock clock, ZoneId timeZone) {
		this.events = events;
		this.sections = sections;
		this.clock = clock;
		this.timeZone = timeZone;
	}

	/** Events that have not started, the next one first. An empty title finds all of them. */
	PageResponse<PublicEventSummary> search(String title, int page) {
		PageRequest soonestFirst = PageRequest.of(page, PageResponse.PAGE_SIZE, Sort.by("startsAt", "id"));
		return PageResponse.from(events.findByStatusAndStartsAtAfterAndTitleContaining(EventStatus.APPROVED,
				clock.instant(), title.strip(), soonestFirst), event -> PublicEventSummary.from(event, timeZone));
	}

	@Transactional(readOnly = true)
	public PublicEventResponse get(long id) {
		Event event = events.findByIdAndStatus(id, EventStatus.APPROVED).orElseThrow(EventErrors::notFound);
		boolean onSale = event.getStartsAt().isAfter(clock.instant());
		return PublicEventResponse.from(event, sections.findByEventIdOrderById(id), onSale, timeZone);
	}

}
