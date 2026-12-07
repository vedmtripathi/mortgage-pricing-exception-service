package com.mortgage.pricing.repository;

import com.mortgage.pricing.domain.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link IdempotencyRecord} entities in {@code idempotency_records}.
 */
public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, String> {
} // ends: interface
