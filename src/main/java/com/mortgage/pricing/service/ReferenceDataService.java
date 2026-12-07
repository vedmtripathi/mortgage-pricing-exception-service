package com.mortgage.pricing.service;

import com.mortgage.pricing.api.dto.ApplicationSummaryResponse;
import com.mortgage.pricing.api.dto.UserSummaryResponse;
import com.mortgage.pricing.repository.AppUserRepository;
import com.mortgage.pricing.repository.MortgageApplicationRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only service exposing seeded mortgage applications and internal user personas.
 */
@Service
public class ReferenceDataService {

    private final MortgageApplicationRepository applicationRepository;
    private final AppUserRepository userRepository;

    /**
     * Constructs the reference data service.
     *
     * @param applicationRepository mortgage application repository
     * @param userRepository internal user repository
     */
    public ReferenceDataService(
            MortgageApplicationRepository applicationRepository,
            AppUserRepository userRepository) {
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
    } // ends: constructor

    /**
     * Lists all mortgage applications sorted ascending by {@code applicationId}.
     *
     * @return sorted list of application summaries
     */
    @Transactional(readOnly = true)
    public List<ApplicationSummaryResponse> listApplications() {
        return applicationRepository.findAll(Sort.by(Sort.Direction.ASC, "applicationId"))
                .stream()
                .map(ApplicationSummaryResponse::from)
                .toList();
    } // ends: listApplications

    /**
     * Lists all internal users sorted ascending by {@code userId}.
     *
     * @return sorted list of user summaries
     */
    @Transactional(readOnly = true)
    public List<UserSummaryResponse> listUsers() {
        return userRepository.findAll(Sort.by(Sort.Direction.ASC, "userId"))
                .stream()
                .map(UserSummaryResponse::from)
                .toList();
    } // ends: listUsers
} // ends: class
