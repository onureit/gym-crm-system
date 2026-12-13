package kz.olzhas.service;

import kz.olzhas.dao.UserDao;
import kz.olzhas.exceptions.ConflictException;
import kz.olzhas.exceptions.ForbiddenException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.model.User;
import kz.olzhas.util.Validator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Operations shared by every user, whatever their role (trainee or trainer). */
@Service
@Transactional
public class UserService {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserService.class);

    private final UserDao userDao;
    private final AuthenticationService authenticationService;
    private final GymMetrics metrics;

    public UserService(UserDao userDao, AuthenticationService authenticationService,
            GymMetrics metrics) {
        this.userDao = userDao;
        this.authenticationService = authenticationService;
        this.metrics = metrics;
    }

    public void changePassword(String username, String oldPassword, String newPassword) {
        String password = Validator.requireText(newPassword, "New password");
        User user = authenticationService.authenticate(username, oldPassword);
        ensureActive(user);
        user.changePassword(password);
        userDao.update(user);
        LOGGER.info("Changed password of user {}", username);
    }

    /**
     * Activates or deactivates a user. Not idempotent: asking for the state the user is already in
     * is rejected, so a repeated call fails instead of silently succeeding.
     */
    public void changeActiveStatus(User user, boolean active) {
        if (user.isActive() == active) {
            LOGGER.warn("User {} is already {}", user.getUsername(), describe(active));
            throw new ConflictException(
                    "User " + user.getUsername() + " is already " + describe(active) + ".");
        }
        user.setActive(active);
        userDao.update(user);
        metrics.userStatusChanged(active);
        LOGGER.info("User {} is now {}", user.getUsername(), describe(active));
    }

    public void ensureActive(User user) {
        if (!user.isActive()) {
            LOGGER.warn("Rejected request from deactivated user {}", user.getUsername());
            throw new ForbiddenException("User " + user.getUsername() + " is deactivated.");
        }
    }

    private static String describe(boolean active) {
        return active ? "active" : "inactive";
    }
}
