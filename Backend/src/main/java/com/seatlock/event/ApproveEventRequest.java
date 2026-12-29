package com.seatlock.event;

import jakarta.validation.constraints.NotNull;

/** The version is the one the admin saw, so nobody approves something they have not read. */
record ApproveEventRequest(@NotNull(message = "The event version is missing.") Long version) {
}
