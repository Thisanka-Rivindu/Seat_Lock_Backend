package com.seatlock.event;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface EventRepository extends JpaRepository<Event, Long> {

	Page<Event> findByOrganizerId(long organizerId, Pageable pageable);

	Page<Event> findByStatus(EventStatus status, Pageable pageable);

	/** Capital letters do not matter, because of how MySQL compares text. */
	Page<Event> findByStatusAndStartsAtAfterAndTitleContaining(EventStatus status, Instant time, String title,
			Pageable pageable);

	Optional<Event> findByIdAndStatus(long id, EventStatus status);

	Optional<Event> findByIdAndOrganizerId(long id, long organizerId);

	/** Locks the event until the transaction ends, so it cannot be approved in the middle of an edit. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from Event e where e.id = :id and e.organizerId = :organizerId")
	Optional<Event> findOwnForUpdate(long id, long organizerId);

	/** The same lock, for admins. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from Event e where e.id = :id")
	Optional<Event> findByIdForUpdate(long id);

}
