package com.seatlock.auth;

import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

/** Lets other modules read users without using the repository of this module. */
@Service
public class UserLookup {

	private final UserRepository users;

	UserLookup(UserRepository users) {
		this.users = users;
	}

	/** Loads all the users with one query. The key is the user ID. */
	public Map<Long, UserInfo> findUsers(Collection<Long> ids) {
		return users.findAllById(ids).stream()
				.map(user -> new UserInfo(user.getId(), user.getEmail(), user.getFullName()))
				.collect(Collectors.toMap(UserInfo::id, Function.identity()));
	}

}
