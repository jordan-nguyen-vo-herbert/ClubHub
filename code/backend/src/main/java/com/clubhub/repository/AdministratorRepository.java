package com.clubhub.repository;

import com.clubhub.entities.Administrator;
import java.util.Optional;

import org.springframework.data.repository.CrudRepository;

public interface AdministratorRepository extends CrudRepository<Administrator, Long> {
    // Sign-in and startup look the administrator up by username, already in lowercase (FR-009-01, FR-009-02)
    Optional<Administrator> findByUsername(String username);
}
