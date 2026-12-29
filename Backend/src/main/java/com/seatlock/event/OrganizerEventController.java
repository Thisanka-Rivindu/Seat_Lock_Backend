package com.seatlock.event;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.seatlock.common.PageResponse;
import com.seatlock.common.security.CurrentUser;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Only organizers reach this. SecurityConfig protects every address under /api/organizer. */
@RestController
@RequestMapping("/api/organizer/events")
class OrganizerEventController {

	private final OrganizerEventService eventService;

	OrganizerEventController(OrganizerEventService eventService) {
		this.eventService = eventService;
	}

	/** The request has two parts: "event" with the details as JSON, and "image" with the file. */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	OrganizerEventResponse create(@AuthenticationPrincipal CurrentUser user,
			@Valid @RequestPart("event") CreateEventRequest event, @RequestPart("image") MultipartFile image) {
		return eventService.create(user.id(), event, image);
	}

	@GetMapping
	PageResponse<OrganizerEventSummary> list(@AuthenticationPrincipal CurrentUser user,
			@RequestParam(defaultValue = "0") @Min(0) @Max(1_000_000) int page) {
		return eventService.list(user.id(), page);
	}

	@GetMapping("/{id}")
	OrganizerEventResponse get(@AuthenticationPrincipal CurrentUser user, @PathVariable long id) {
		return eventService.get(user.id(), id);
	}

	@PatchMapping("/{id}")
	OrganizerEventResponse update(@AuthenticationPrincipal CurrentUser user, @PathVariable long id,
			@Valid @RequestBody UpdateEventRequest event) {
		return eventService.update(user.id(), id, event);
	}

	@PostMapping("/{id}/resubmit")
	OrganizerEventResponse resubmit(@AuthenticationPrincipal CurrentUser user, @PathVariable long id) {
		return eventService.resubmit(user.id(), id);
	}

	@PutMapping("/{id}/image")
	OrganizerEventResponse replaceImage(@AuthenticationPrincipal CurrentUser user, @PathVariable long id,
			@RequestPart("image") MultipartFile image) {
		return eventService.replaceImage(user.id(), id, image);
	}

}
