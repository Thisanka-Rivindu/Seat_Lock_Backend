package com.seatlock.event;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seatlock.auth.UserInfo;
import com.seatlock.auth.UserLookup;
import com.seatlock.common.ApiException;
import com.seatlock.common.PageResponse;

/** What admins do with the events of all organizers. */
@Service
class AdminEventService {

	private final EventRepository events;

	private final SectionRepository sections;

	private final UserLookup userLookup;

	private final Clock clock;

	private final ZoneId timeZone;

	AdminEventService(EventRepository events, SectionRepository sections, UserLookup userLookup, Clock clock,
			ZoneId timeZone) {
		this.events = events;
		this.sections = sections;
		this.userLookup = userLookup;
		this.clock = clock;
		this.timeZone = timeZone;
	}

	/** Without a status, lists all events. */
	PageResponse<AdminEventSummary> list(EventStatus status, int page) {
		PageRequest newestFirst = PageRequest.of(page, PageResponse.PAGE_SIZE, Sort.by("id").descending());
		Page<Event> found = status == null ? events.findAll(newestFirst) : events.findByStatus(status, newestFirst);
		Map<Long, UserInfo> organizers = userLookup
				.findUsers(found.stream().map(Event::getOrganizerId).distinct().toList());
		return PageResponse.from(found,
				event -> AdminEventSummary.from(event, organizers.get(event.getOrganizerId()), timeZone));
	}

	@Transactional(readOnly = true)
	public AdminEventResponse get(long id) {
		return toResponse(events.findById(id).orElseThrow(EventErrors::notFound));
	}

	/** Rule 7. */
	@Transactional
	public AdminEventResponse approve(long id, ApproveEventRequest request) {
		Event event = lockEventToReview(id, request.version());
		if (!event.getStartsAt().isAfter(clock.instant())) {
			throw new ApiException(HttpStatus.CONFLICT, "EVENT_STARTED",
					"The start time has passed, so the event cannot be approved.");
		}
		event.approve();
		return save(event);
	}

	/** Rule 8. */
	@Transactional
	public AdminEventResponse reject(long id, RejectEventRequest request) {
		Event event = lockEventToReview(id, request.version());
		event.reject(request.reason());
		return save(event);
	}

	/** Rule 13. An event that has already started can be cancelled too. */
	@Transactional
	public AdminEventResponse cancel(long id) {
		Event event = events.findByIdForUpdate(id).orElseThrow(EventErrors::notFound);
		if (event.getStatus() != EventStatus.APPROVED) {
			throw new ApiException(HttpStatus.CONFLICT, "EVENT_NOT_APPROVED", "Only an approved event can be cancelled.");
		}
		event.cancel();
		return save(event);
	}

	private Event lockEventToReview(long id, long versionSeen) {
		Event event = events.findByIdForUpdate(id).orElseThrow(EventErrors::notFound);
		if (event.getStatus() != EventStatus.PENDING) {
			throw new ApiException(HttpStatus.CONFLICT, "EVENT_NOT_PENDING", "This event is not waiting for approval.");
		}
		if (event.getVersion() != versionSeen) {
			throw new ApiException(HttpStatus.CONFLICT, "EVENT_CHANGED",
					"The organizer has changed this event. Please look at it again.");
		}
		return event;
	}

	private AdminEventResponse save(Event event) {
		event.markChanged(clock.instant());
		// Save now, so that the answer has the new version
		events.flush();
		return toResponse(event);
	}

	private AdminEventResponse toResponse(Event event) {
		UserInfo organizer = userLookup.findUsers(Set.of(event.getOrganizerId())).get(event.getOrganizerId());
		return AdminEventResponse.from(event, sections.findByEventIdOrderById(event.getId()), organizer, timeZone);
	}

}
