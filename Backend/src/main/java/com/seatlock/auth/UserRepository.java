package com.seatlock.auth;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface UserRepository extends JpaRepository<User, Long> {

	boolean existsByRole(Role role);

	boolean existsByEmail(String email);

	Optional<User> findByEmail(String email);

	/** Capital letters do not matter, because of how MySQL compares text. */
	Page<User> findByEmailContainingOrFullNameContaining(String email, String fullName, Pageable pageable);

	/** Locks the row until the transaction ends, so two changes to one user cannot overwrite each other. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from User u where u.id = :id")
	Optional<User> findByIdForUpdate(long id);

}
