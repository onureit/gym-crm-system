package kz.olzhas.service;

import kz.olzhas.dao.UserDao;
import kz.olzhas.exceptions.AuthenticationException;
import kz.olzhas.exceptions.ConflictException;
import kz.olzhas.exceptions.ForbiddenException;
import kz.olzhas.metrics.GymMetrics;
import kz.olzhas.model.User;
import kz.olzhas.util.Validator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UserService {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserService.class);

    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder;
    private final GymMetrics metrics;

    public UserService(UserDao userDao, PasswordEncoder passwordEncoder, GymMetrics metrics) {
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
        this.metrics = metrics;
    }

    @Transactional(readOnly = true)
    public User getByUsername(String username) {
        return userDao.findByUsername(username).orElseThrow(() -> {
            LOGGER.warn("Authenticated user {} no longer exists", username);

            return new AuthenticationException("User " + username + " does not exist.");
        });
    }

    public String hashPassword(String rawPassword) {
        return passwordEncoder.encode(rawPassword);
    }

    public void changePassword(String username, String oldPassword, String newPassword) {
        String password = Validator.requireText(newPassword, "New password");
        User user = getByUsername(username);
        if (oldPassword == null || !passwordEncoder.matches(oldPassword, user.getPassword())) {
            LOGGER.warn("Password change rejected for user {}: old password does not match", username);
            throw new AuthenticationException("Old password is incorrect.");
        }
        user.changePassword(passwordEncoder.encode(password));
        userDao.update(user);
        LOGGER.info("Changed password of user {}", username);
    }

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
