package kz.olzhas.dao;

import kz.olzhas.model.User;

import java.util.Optional;

public interface UserDao {
    boolean existsByUsername(String username);

    Optional<User> findByUsername(String username);

    User update(User user);
}
