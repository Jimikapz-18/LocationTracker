package com.locationtracker.security;

import java.security.Principal;
import java.util.UUID;

/**
 * The signed-in user, rebuilt from the JWT on every request.
 * {@link #getName()} returns the user id so STOMP user destinations can address a user by id.
 */
public record AuthenticatedUser(UUID id, String name, String email) implements Principal {

    @Override
    public String getName() {
        return id.toString();
    }
}
