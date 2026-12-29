package com.seatlock.event;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.seatlock.common.PageResponse;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Everyone can use this without logging in. */
@RestController
@RequestMapping("/api/events")
class PublicEventController {

	private final PublicEventService eventService;

	PublicEventController(PublicEventService eventService) {
		this.eventService = eventService;
	}

	@GetMapping
	PageResponse<PublicEventSummary> search(@RequestParam(defaultValue = "") String title,
			@RequestParam(defaultValue = "0") @Min(0) @Max(1_000_000) int page) {
		return eventService.search(title, page);
	}

	@GetMapping("/{id}")
	PublicEventResponse get(@PathVariable long id) {
		return eventService.get(id);
	}

}
