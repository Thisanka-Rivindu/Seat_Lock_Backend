package com.seatlock.event;

import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Creates and deletes many seats at once. Plain SQL is much faster here than saving them one by one. */
@Component
class SeatWriter {

	private static final int SEATS_PER_INSERT = 1000;

	private final JdbcTemplate jdbc;

	SeatWriter(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	void createSeats(Section section) {
		List<Object> values = new ArrayList<>();
		for (int row = 1; row <= section.getRowCount(); row++) {
			for (int seat = 1; seat <= section.getSeatsPerRow(); seat++) {
				values.addAll(List.of(section.getId(), row, seat));
				if (values.size() == SEATS_PER_INSERT * 3) {
					insert(values);
					values.clear();
				}
			}
		}
		if (!values.isEmpty()) {
			insert(values);
		}
	}

	void deleteSeatsOfEvent(long eventId) {
		jdbc.update("DELETE seats FROM seats JOIN sections ON sections.id = seats.section_id WHERE sections.event_id = ?",
				eventId);
	}

	private void insert(List<Object> values) {
		String rows = "(?, ?, ?), ".repeat(values.size() / 3 - 1) + "(?, ?, ?)";
		jdbc.update("INSERT INTO seats (section_id, row_no, seat_no) VALUES " + rows, values.toArray());
	}

}
