package com.seatlock.event;

import java.math.BigDecimal;

record SectionResponse(Long id, String name, int rows, int seatsPerRow, BigDecimal price) {

	static SectionResponse from(Section section) {
		return new SectionResponse(section.getId(), section.getName(), section.getRowCount(),
				section.getSeatsPerRow(), section.getPrice());
	}

}
