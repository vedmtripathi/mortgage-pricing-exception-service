package com.mortgage.pricing.repository;

import com.mortgage.pricing.domain.PricingExceptionHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for append-only {@link PricingExceptionHistory} audit records.
 */
public interface PricingExceptionHistoryRepository extends JpaRepository<PricingExceptionHistory, Long> {

    /**
     * Fetches chronological audit entries for a given pricing exception request.
     *
     * @param requestId pricing exception request UUID
     * @return history entries ordered by timestamp and surrogate ID ascending
     */
    List<PricingExceptionHistory> findByRequestIdOrderByOccurredAtAscIdAsc(String requestId);
} // ends: interface
