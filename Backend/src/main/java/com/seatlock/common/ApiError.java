package com.seatlock.common;

/** The body of every error answer. */
public record ApiError(String code, String message) {
}
