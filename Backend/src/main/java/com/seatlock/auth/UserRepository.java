package com.seatlock.auth;

import org.springframework.data.jpa.repository.JpaRepository;

interface UserRepository extends JpaRepository<User, Long> {

	boolean existsByRole(Role role);

	boolean existsByEmail(String email);

}
