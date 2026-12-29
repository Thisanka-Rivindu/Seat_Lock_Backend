package com.seatlock.event;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.seatlock.common.ApiException;
import com.seatlock.common.PageResponse;

/** What organizers do with their own events. An event of someone else is "not found" (rule 9). */
@Service
class OrganizerEventService {

	private static final int MAX_SEATS_PER_EVENT = 5000;

	private final EventRepository events;

	private final SectionRepository sections;

	private final SeatWriter seatWriter;

	private final ImageStorage imageStorage;

	private final Clock clock;

	private final ZoneId timeZone;

	OrganizerEventService(EventRepository events, SectionRepository sections, SeatWriter seatWriter,
			ImageStorage imageStorage, Clock clock, ZoneId timeZone) {
		this.events = events;
		this.sections = sections;
		this.seatWriter = seatWriter;
		this.imageStorage = imageStorage;
		this.clock = clock;
		this.timeZone = timeZone;
	}

	@Transactional
	public OrganizerEventResponse create(long organizerId, CreateEventRequest request, MultipartFile image) {
		Instant startsAt = toInstant(request.startsAt());
		checkStartsInFuture(startsAt);
		checkSections(request.sections());

		Event event = events.save(new Event(organizerId, request.title(), request.description(), request.venue(),
				startsAt, imageStorage.save(image), clock.instant()));
		return OrganizerEventResponse.from(event, createSections(event, request.sections()), timeZone);
	}

	PageResponse<OrganizerEventSummary> list(long organizerId, int page) {
		PageRequest newestFirst = PageRequest.of(page, PageResponse.PAGE_SIZE, Sort.by("id").descending());
		return PageResponse.from(events.findByOrganizerId(organizerId, newestFirst),
				event -> OrganizerEventSummary.from(event, timeZone));
	}

	@Transactional(readOnly = true)
	public OrganizerEventResponse get(long organizerId, long id) {
		Event event = events.findByIdAndOrganizerId(id, organizerId)
				.orElseThrow(EventErrors::notFound);
		return toResponse(event);
	}

	/** Rules 11 and 12: everything can change before approval, but only the description after it. */
	@Transactional
	public OrganizerEventResponse update(long organizerId, long id, UpdateEventRequest request) {
		Event event = lockEditableEvent(organizerId, id);
		if (event.getStatus() == EventStatus.APPROVED && request.changesMoreThanDescription()) {
			throw new ApiException(HttpStatus.CONFLICT, "EVENT_ALREADY_APPROVED",
					"After approval, you can change only the description and image.");
		}

		if (request.title() != null) {
			event.setTitle(request.title());
		}
		if (request.description() != null) {
			event.setDescription(request.description());
		}
		if (request.venue() != null) {
			event.setVenue(request.venue());
		}
		if (request.startsAt() != null) {
			event.setStartsAt(toInstant(request.startsAt()));
		}
		if (event.getStatus() != EventStatus.APPROVED) {
			checkStartsInFuture(event.getStartsAt());
		}
		if (request.sections() != null) {
			checkSections(request.sections());
			// Safe, because an event has no bookings before it is approved
			seatWriter.deleteSeatsOfEvent(id);
			sections.deleteByEventId(id);
			createSections(event, request.sections());
		}
		event.markChanged(clock.instant());
		return toResponse(event);
	}

	@Transactional
	public OrganizerEventResponse replaceImage(long organizerId, long id, MultipartFile image) {
		Event event = lockEditableEvent(organizerId, id);
		imageStorage.deleteAfterCommit(event.getImageFilename());
		event.setImageFilename(imageStorage.save(image));
		event.markChanged(clock.instant());
		return toResponse(event);
	}

	/** Rule 8: a rejected event goes back to the admins. */
	@Transactional
	public OrganizerEventResponse resubmit(long organizerId, long id) {
		Event event = events.findOwnForUpdate(id, organizerId).orElseThrow(EventErrors::notFound);
		if (event.getStatus() != EventStatus.REJECTED) {
			throw new ApiException(HttpStatus.CONFLICT, "EVENT_NOT_REJECTED", "Only a rejected event can be resubmitted.");
		}
		checkStartsInFuture(event.getStartsAt());
		event.resubmit();
		event.markChanged(clock.instant());
		return toResponse(event);
	}

	private Event lockEditableEvent(long organizerId, long id) {
		Event event = events.findOwnForUpdate(id, organizerId).orElseThrow(EventErrors::notFound);
		if (event.getStatus() == EventStatus.CANCELLED) {
			throw new ApiException(HttpStatus.CONFLICT, "EVENT_CANCELLED", "A cancelled event cannot be changed.");
		}
		return event;
	}

	/** Rule 10: the system creates the seats from the rows and the seats per row. */
	private List<Section> createSections(Event event, List<SectionRequest> requests) {
		return requests.stream().map(request -> {
			Section section = sections.save(new Section(event.getId(), request.name(), request.rows(),
					request.seatsPerRow(), request.price()));
			seatWriter.createSeats(section);
			return section;
		}).toList();
	}

	private void checkStartsInFuture(Instant startsAt) {
		if (!startsAt.isAfter(clock.instant())) {
			throw invalid("The start time must be in the future.");
		}
	}

	private static void checkSections(List<SectionRequest> requests) {
		Set<String> names = new HashSet<>();
		long seats = 0;
		for (SectionRequest request : requests) {
			if (!names.add(request.name().toLowerCase(Locale.ROOT))) {
				throw invalid("Two sections cannot have the same name.");
			}
			seats += (long) request.rows() * request.seatsPerRow();
		}
		if (seats > MAX_SEATS_PER_EVENT) {
			throw invalid("An event can have at most 5,000 seats.");
		}
	}

	private Instant toInstant(LocalDateTime time) {
		return time.atZone(timeZone).toInstant();
	}

	private OrganizerEventResponse toResponse(Event event) {
		return OrganizerEventResponse.from(event, sections.findByEventIdOrderById(event.getId()), timeZone);
	}

	private static ApiException invalid(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
	}

}
