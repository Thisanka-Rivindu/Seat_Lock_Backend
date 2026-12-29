package com.seatlock.event;

import org.springframework.http.HttpStatus;

import com.seatlock.common.ApiException;

final class EventErrors {

	private EventErrors() {
	}

	static ApiException notFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND", "Event not found.");
	}

}
