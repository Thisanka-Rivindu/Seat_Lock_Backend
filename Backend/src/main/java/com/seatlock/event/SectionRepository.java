package com.seatlock.event;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SectionRepository extends JpaRepository<Section, Long> {

	List<Section> findByEventIdOrderById(long eventId);

	@Modifying
	@Query("delete from Section s where s.eventId = :eventId")
	void deleteByEventId(long eventId);

}
