package com.seatlock.common.security;

/** The user who sent the request, as saved in MySQL now. */
public record CurrentUser(long id, String role, boolean blocked) {
}
