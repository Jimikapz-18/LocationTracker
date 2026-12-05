package com.locationtracker.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.locationtracker.model.User;

public interface UserRepository extends JpaRepository<User, UUID> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByUserName(String userName);

    Optional<User> findByEmailIgnoreCase(String email);

    List<User> findByUserNameContainingIgnoreCaseAndIdNot(String userName, UUID excludedUserId);
}
