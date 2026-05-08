package org.exalt.gateway.auth;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory user store. Production replaces this with a real database
 * (e.g. a dedicated auth-service backed by PostgreSQL). The contract
 * (register / authenticate) is the same so the controller doesn't change.
 */
@Component
public class UserStore {

    private final Map<String, UserRecord> users = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(0);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    public UserRecord register(String username, String password, String role) {
        if (users.containsKey(username)) {
            throw new IllegalArgumentException("username already taken: " + username);
        }
        long id = idGen.incrementAndGet();
        UserRecord user = new UserRecord(id, username, encoder.encode(password), role);
        users.put(username, user);
        return user;
    }

    public Optional<UserRecord> authenticate(String username, String password) {
        UserRecord user = users.get(username);
        if (user == null || !encoder.matches(password, user.passwordHash())) {
            return Optional.empty();
        }
        return Optional.of(user);
    }

    public Optional<UserRecord> findByUsername(String username) {
        return Optional.ofNullable(users.get(username));
    }
}
