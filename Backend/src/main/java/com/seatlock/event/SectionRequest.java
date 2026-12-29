package com.seatlock.event;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record SectionRequest(
		@NotBlank(message = "Every section needs a name.")
		@Size(max = 50, message = "A section name can have at most 50 characters.")
		String name,

		@NotNull(message = "Every section needs a number of rows.")
		@Min(value = 1, message = "A section needs at least 1 row.")
		@Max(value = 5000, message = "A section has too many rows.")
		Integer rows,

		@NotNull(message = "Every section needs a number of seats per row.")
		@Min(value = 1, message = "A row needs at least 1 seat.")
		@Max(value = 5000, message = "A row has too many seats.")
		Integer seatsPerRow,

		@NotNull(message = "Every section needs a price.")
		@DecimalMin(value = "0.01", message = "The price must be more than 0.")
		@Digits(integer = 8, fraction = 2, message = "The price is too large or has more than 2 decimals.")
		BigDecimal price) {

	SectionRequest {
		name = name == null ? null : name.strip();
	}

}
