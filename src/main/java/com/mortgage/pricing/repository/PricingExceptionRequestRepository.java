package com.mortgage.pricing.repository;

import com.mortgage.pricing.domain.PricingExceptionRequest;
import com.mortgage.pricing.domain.RequestStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link PricingExceptionRequest} aggregates.
 */
public interface PricingExceptionRequestRepository extends JpaRepository<PricingExceptionRequest, String> {

    /** @return all pricing exception requests ordered newest first */
    List<PricingExceptionRequest> findAllByOrderByCreatedAtDesc();

    /**
     * @param applicationId mortgage application ID
     * @return requests for the application ordered newest first
     */
    List<PricingExceptionRequest> findByApplicationIdOrderByCreatedAtDesc(String applicationId);

    /**
     * @param status lifecycle status filter
     * @return requests in the given status ordered newest first
     */
    List<PricingExceptionRequest> findByStatusOrderByCreatedAtDesc(RequestStatus status);

    /**
     * @param applicationId mortgage application ID
     * @param status lifecycle status filter
     * @return matching requests ordered newest first
     */
    List<PricingExceptionRequest> findByApplicationIdAndStatusOrderByCreatedAtDesc(
            String applicationId, RequestStatus status);

    /**
     * @param applicationId mortgage application ID
     * @param status lifecycle status (typically {@code APPROVED})
     * @return most recently decided request matching application and status
     */
    Optional<PricingExceptionRequest> findFirstByApplicationIdAndStatusOrderByDecidedAtDesc(
            String applicationId, RequestStatus status);

    /**
     * @param applicationId mortgage application ID
     * @param status lifecycle status
     * @return {@code true} if at least one matching request exists
     */
    boolean existsByApplicationIdAndStatus(String applicationId, RequestStatus status);
} // ends: interface
