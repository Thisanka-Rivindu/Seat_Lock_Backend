package com.seatlock.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.seatlock.common.ApiException;
import com.seatlock.common.security.CurrentUser;
import com.seatlock.common.security.CurrentUserLoader;

@Service
class AuthService implements CurrentUserLoader {

	/** BCrypt cannot use more than this. */
	private static final int MAX_PASSWORD_BYTES = 72;

	private final UserRepository users;

	private final PasswordEncoder passwordEncoder;

	private final Clock clock;

	private final String unusedHash;

	AuthService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
		this.unusedHash = passwordEncoder.encode("not a real password");
	}

	UserResponse register(RegisterRequest request) {
		if (request.password().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "The password is too long.");
		}
		if (users.existsByEmail(request.email())) {
			throw emailAlreadyUsed();
		}
		User user = new User(request.email(), passwordEncoder.encode(request.password()), request.fullName(),
				Role.CUSTOMER, clock.instant());
		try {
			return UserResponse.from(users.saveAndFlush(user));
		}
		catch (DataIntegrityViolationException ex) {
			// Someone registered the same email at the same moment. The unique key stopped the second one.
			throw emailAlreadyUsed();
		}
	}

	UserResponse login(LoginRequest request) {
		Optional<User> user = users.findByEmail(User.normalizeEmail(request.email()));
		// Always check a hash, so the time taken does not show whether the email exists
		boolean correct = passwordEncoder.matches(request.password(), user.map(User::getPasswordHash).orElse(unusedHash));
		if (user.isEmpty() || !correct) {
			throw new ApiException(HttpStatus.UNAUTHORIZED, "WRONG_LOGIN_DETAILS", "The email or password is wrong.");
		}
		if (user.get().getStatus() == UserStatus.BLOCKED) {
			throw new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_BLOCKED", "Your account is blocked.");
		}
		return UserResponse.from(user.get());
	}

	UserResponse getUser(long id) {
		return users.findById(id).map(UserResponse::from)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found."));
	}

	@Override
	public Optional<CurrentUser> loadCurrentUser(long userId) {
		return users.findById(userId)
				.map(user -> new CurrentUser(user.getId(), user.getRole().name(), user.getStatus() == UserStatus.BLOCKED));
	}

	private static ApiException emailAlreadyUsed() {
		return new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_USED", "This email address is already used.");
	}

}
