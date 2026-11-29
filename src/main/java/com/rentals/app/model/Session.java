package com.rentals.app.model;

/**
 * Details for the property owner who is currently signed in.
 */
public record Session(
        int id,
        String username,
        String fullName,
        String role,
        String email
) {
}
