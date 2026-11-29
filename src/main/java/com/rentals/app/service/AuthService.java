package com.rentals.app.service;

import com.rentals.app.db.Database;
import com.rentals.app.model.Session;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Checks login credentials and creates the signed-in session.
 */
public class AuthService {

    public Optional<Session> login(String username, String password) {
        List<Map<String, Object>> users = Database.query(
                "SELECT * FROM users WHERE username = ? AND status = 'Active'",
                username
        );

        if (users.isEmpty()) {
            return Optional.empty();
        }

        Map<String, Object> user = users.get(0);
        String storedHash = String.valueOf(user.get("password_hash"));

        if (!Passwords.verify(password, storedHash)) {
            return Optional.empty();
        }

        Session session = new Session(
                ((Number) user.get("id")).intValue(),
                username,
                String.valueOf(user.get("full_name")),
                String.valueOf(user.get("role")),
                String.valueOf(user.get("email"))
        );

        Database.log(username, "LOGIN", "Signed in");
        return Optional.of(session);
    }
}
