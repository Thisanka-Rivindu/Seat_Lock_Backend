package com.seatlock.event;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.seatlock.common.PageResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Only admins reach this. SecurityConfig protects every address under /api/admin. */
@RestController
@RequestMapping("/api/admin/events")
class AdminEventController {

	private final AdminEventService eventService;

	AdminEventController(AdminEventService eventService) {
		this.eventService = eventService;
	}

	@GetMapping
	PageResponse<AdminEventSummary> list(@RequestParam(required = false) EventStatus status,
			@RequestParam(defaultValue = "0") @Min(0) @Max(1_000_000) int page) {
		return eventService.list(status, page);
	}

	@GetMapping("/{id}")
	AdminEventResponse get(@PathVariable long id) {
		return eventService.get(id);
	}

	@PostMapping("/{id}/approve")
	AdminEventResponse approve(@PathVariable long id, @Valid @RequestBody ApproveEventRequest request) {
		return eventService.approve(id, request);
	}

	@PostMapping("/{id}/reject")
	AdminEventResponse reject(@PathVariable long id, @Valid @RequestBody RejectEventRequest request) {
		return eventService.reject(id, request);
	}

	@PostMapping("/{id}/cancel")
	AdminEventResponse cancel(@PathVariable long id) {
		return eventService.cancel(id);
	}

}
