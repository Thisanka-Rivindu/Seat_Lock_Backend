package com.seatlock.auth;

/** What other modules may know about a user. */
public record UserInfo(long id, String email, String fullName) {
}
