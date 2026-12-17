package com.payflow.payment.security;

import java.util.UUID;

/** Authenticated identity extracted from a validated Identity Service access token. */
public record AuthenticatedUser(Long userId, UUID publicUserId) {

    public AuthenticatedUser {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Invalid internal user ID");
        }
        if (publicUserId == null) {
            throw new IllegalArgumentException("Public user ID is required");
        }
    }
}
