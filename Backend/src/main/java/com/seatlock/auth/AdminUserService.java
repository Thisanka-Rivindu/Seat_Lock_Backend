package com.seatlock.auth;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seatlock.common.ApiException;
import com.seatlock.common.PageResponse;

@Service
class AdminUserService {

	private final UserRepository users;

	AdminUserService(UserRepository users) {
		this.users = users;
	}

	/** Finds users by a part of their email or name. An empty search finds everyone. Newest first. */
	PageResponse<AdminUserResponse> search(String search, int page) {
		String text = search.strip();
		PageRequest newestFirst = PageRequest.of(page, PageResponse.PAGE_SIZE, Sort.by("id").descending());
		return PageResponse.from(users.findByEmailContainingOrFullNameContaining(text, text, newestFirst),
				AdminUserResponse::from);
	}

	/** Rule 2. */
	@Transactional
	public AdminUserResponse makeOrganizer(long id) {
		User user = lockUser(id);
		if (user.getRole() != Role.CUSTOMER) {
			throw new ApiException(HttpStatus.CONFLICT, "NOT_A_CUSTOMER",
					"Only a customer can be changed into an organizer.");
		}
		user.makeOrganizer();
		return AdminUserResponse.from(user);
	}

	/** Rule 6: this also stops admins from blocking themselves, because they are admins too. */
	@Transactional
	public AdminUserResponse block(long id) {
		User user = lockUser(id);
		if (user.getRole() == Role.ADMIN) {
			throw new ApiException(HttpStatus.CONFLICT, "CANNOT_BLOCK_ADMIN", "Admins cannot be blocked.");
		}
		user.block();
		return AdminUserResponse.from(user);
	}

	@Transactional
	public AdminUserResponse unblock(long id) {
		User user = lockUser(id);
		user.unblock();
		return AdminUserResponse.from(user);
	}

	private User lockUser(long id) {
		return users.findByIdForUpdate(id)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found."));
	}

}
