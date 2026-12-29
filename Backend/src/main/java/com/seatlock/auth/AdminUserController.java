package com.seatlock.auth;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.seatlock.common.PageResponse;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Only admins reach this. SecurityConfig protects every address under /api/admin. */
@RestController
@RequestMapping("/api/admin/users")
class AdminUserController {

	private final AdminUserService adminUserService;

	AdminUserController(AdminUserService adminUserService) {
		this.adminUserService = adminUserService;
	}

	@GetMapping
	PageResponse<AdminUserResponse> search(@RequestParam(defaultValue = "") String search,
			@RequestParam(defaultValue = "0") @Min(0) @Max(1_000_000) int page) {
		return adminUserService.search(search, page);
	}

	@PostMapping("/{id}/make-organizer")
	AdminUserResponse makeOrganizer(@PathVariable long id) {
		return adminUserService.makeOrganizer(id);
	}

	@PostMapping("/{id}/block")
	AdminUserResponse block(@PathVariable long id) {
		return adminUserService.block(id);
	}

	@PostMapping("/{id}/unblock")
	AdminUserResponse unblock(@PathVariable long id) {
		return adminUserService.unblock(id);
	}

}
