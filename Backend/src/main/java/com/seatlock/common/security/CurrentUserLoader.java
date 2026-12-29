package com.seatlock.common.security;

import java.util.Optional;

/** Implemented by the auth module, so that common does not depend on it. */
public interface CurrentUserLoader {

	Optional<CurrentUser> loadCurrentUser(long userId);

}
