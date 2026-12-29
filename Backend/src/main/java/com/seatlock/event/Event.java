package com.seatlock.event;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "events")
class Event {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Only the ID, because users belong to the auth module. */
	@Column(nullable = false)
	private Long organizerId;

	@Column(nullable = false, length = 150)
	private String title;

	@Column(nullable = false, length = 5000)
	private String description;

	@Column(nullable = false, length = 200)
	private String venue;

	@Column(nullable = false)
	private Instant startsAt;

	@Column(nullable = false, length = 50)
	private String imageFilename;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, length = 20)
	private EventStatus status;

	@Column(length = 500)
	private String rejectionReason;

	/** Hibernate adds 1 on every change. */
	@Version
	private long version;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	protected Event() {
		// Needed by JPA
	}

	Event(Long organizerId, String title, String description, String venue, Instant startsAt, String imageFilename,
			Instant now) {
		this.organizerId = organizerId;
		this.title = title;
		this.description = description;
		this.venue = venue;
		this.startsAt = startsAt;
		this.imageFilename = imageFilename;
		this.status = EventStatus.PENDING;
		this.createdAt = now;
		this.updatedAt = now;
	}

	/** Call this on every change, also when only the sections change, so that the version goes up. */
	void markChanged(Instant now) {
		this.updatedAt = now;
	}

	void approve() {
		this.status = EventStatus.APPROVED;
	}

	void reject(String reason) {
		this.status = EventStatus.REJECTED;
		this.rejectionReason = reason;
	}

	void resubmit() {
		this.status = EventStatus.PENDING;
		this.rejectionReason = null;
	}

	void cancel() {
		this.status = EventStatus.CANCELLED;
	}

	Long getId() {
		return id;
	}

	Long getOrganizerId() {
		return organizerId;
	}

	String getTitle() {
		return title;
	}

	void setTitle(String title) {
		this.title = title;
	}

	String getDescription() {
		return description;
	}

	void setDescription(String description) {
		this.description = description;
	}

	String getVenue() {
		return venue;
	}

	void setVenue(String venue) {
		this.venue = venue;
	}

	Instant getStartsAt() {
		return startsAt;
	}

	void setStartsAt(Instant startsAt) {
		this.startsAt = startsAt;
	}

	String getImageFilename() {
		return imageFilename;
	}

	void setImageFilename(String imageFilename) {
		this.imageFilename = imageFilename;
	}

	EventStatus getStatus() {
		return status;
	}

	String getRejectionReason() {
		return rejectionReason;
	}

	long getVersion() {
		return version;
	}

}
