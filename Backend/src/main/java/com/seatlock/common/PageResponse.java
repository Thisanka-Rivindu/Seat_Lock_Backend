package com.seatlock.common;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/** One page of a list. The first page is number 0. */
public record PageResponse<T>(List<T> items, int page, int totalPages, long totalItems) {

	public static final int PAGE_SIZE = 20;

	public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> toDto) {
		return new PageResponse<>(page.getContent().stream().map(toDto).toList(), page.getNumber(),
				page.getTotalPages(), page.getTotalElements());
	}

}
