package com.eurochem.testtask.service;

import com.eurochem.testtask.entity.User;
import io.jmix.core.DataManager;
import io.jmix.core.usersubstitution.CurrentUserSubstitution;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Resolves the logged-in {@link User} entity for workflow UI. The object returned by
 * {@link CurrentUserSubstitution#getAuthenticatedUser()} is not always the same instance type
 * as the JPA user entity; this service falls back to lookup by username.
 */
@Component
public class CurrentApplicationUserService {

    private final CurrentUserSubstitution currentUserSubstitution;
    private final DataManager dataManager;

    public CurrentApplicationUserService(CurrentUserSubstitution currentUserSubstitution,
                                         DataManager dataManager) {
        this.currentUserSubstitution = currentUserSubstitution;
        this.dataManager = dataManager;
    }

    public Optional<User> currentUser() {
        Object auth = currentUserSubstitution.getAuthenticatedUser();
        if (auth instanceof User u) {
            return Optional.of(u);
        }
        if (auth instanceof UserDetails ud) {
            String username = ud.getUsername();
            if (username == null || username.isBlank()) {
                return Optional.empty();
            }
            return dataManager.load(User.class)
                    .query("select u from ectt_User u where u.username = :username")
                    .parameter("username", username)
                    .optional();
        }
        return Optional.empty();
    }
}
