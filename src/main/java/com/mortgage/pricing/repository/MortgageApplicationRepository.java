package com.mortgage.pricing.repository;

import com.mortgage.pricing.domain.MortgageApplication;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link MortgageApplication} entities in {@code mortgage_applications}.
 */
public interface MortgageApplicationRepository extends JpaRepository<MortgageApplication, String> {
} // ends: interface
