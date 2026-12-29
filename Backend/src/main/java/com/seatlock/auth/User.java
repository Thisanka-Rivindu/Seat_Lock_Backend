package com.seatlock.auth;

import java.time.Instant;
import java.util.Locale;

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

@Entity
@Table(name = "users")
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true)
	private String email;

	@Column(nullable = false, length = 100)
	private String passwordHash;

	@Column(nullable = false, length = 100)
	private String fullName;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, length = 20)
	private Role role;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, length = 20)
	private UserStatus status;

	@Column(nullable = false)
	private Instant createdAt;

	protected User() {
		// Needed by JPA
	}

	public User(String email, String passwordHash, String fullName, Role role, Instant createdAt) {
		this.email = normalizeEmail(email);
		this.passwordHash = passwordHash;
		this.fullName = fullName;
		this.role = role;
		this.status = UserStatus.ACTIVE;
		this.createdAt = createdAt;
	}

	/** Emails are always saved and searched in lowercase. */
	public static String normalizeEmail(String email) {
		return email.strip().toLowerCase(Locale.ROOT);
	}

	public Long getId() {
		return id;
	}

	public String getEmail() {
		return email;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public String getFullName() {
		return fullName;
	}

	public Role getRole() {
		return role;
	}

	public UserStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	void makeOrganizer() {
		this.role = Role.ORGANIZER;
	}

	void block() {
		this.status = UserStatus.BLOCKED;
	}

	void unblock() {
		this.status = UserStatus.ACTIVE;
	}

}
