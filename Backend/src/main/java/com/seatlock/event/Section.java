package com.seatlock.event;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sections")
class Section {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long eventId;

	@Column(nullable = false, length = 50)
	private String name;

	@Column(nullable = false)
	private int rowCount;

	@Column(nullable = false)
	private int seatsPerRow;

	@Column(nullable = false, precision = 10, scale = 2)
	private BigDecimal price;

	protected Section() {
		// Needed by JPA
	}

	Section(Long eventId, String name, int rowCount, int seatsPerRow, BigDecimal price) {
		this.eventId = eventId;
		this.name = name;
		this.rowCount = rowCount;
		this.seatsPerRow = seatsPerRow;
		this.price = price;
	}

	Long getId() {
		return id;
	}

	String getName() {
		return name;
	}

	int getRowCount() {
		return rowCount;
	}

	int getSeatsPerRow() {
		return seatsPerRow;
	}

	BigDecimal getPrice() {
		return price;
	}

}
