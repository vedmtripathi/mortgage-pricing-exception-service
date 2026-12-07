package com.mortgage.pricing.repository;

import com.mortgage.pricing.domain.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link AppUser} entities in {@code app_users}.
 */
public interface AppUserRepository extends JpaRepository<AppUser, String> {
} // ends: interface
