package com.mortgage.pricing.service;

import com.mortgage.pricing.domain.AppUser;
import com.mortgage.pricing.domain.UserRole;
import com.mortgage.pricing.exception.ForbiddenException;
import com.mortgage.pricing.exception.UnauthorizedException;
import com.mortgage.pricing.repository.AppUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authenticates and authorizes callers via the {@code X-User-Id} header against seeded {@code app_users}.
 */
@Service
public class UserAuthService {

    private final AppUserRepository appUserRepository;

    /**
     * Constructs the authentication service.
     *
     * @param appUserRepository repository of seeded internal users
     */
    public UserAuthService(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    } // ends: constructor

    /**
     * Validates that {@code X-User-Id} is present and resolves to a known internal user.
     *
     * @param userId raw {@code X-User-Id} header value
     * @return authenticated {@link AppUser} entity
     */
    @Transactional(readOnly = true)
    public AppUser authenticate(String userId) {
        // Reject missing or blank X-User-Id with 401 Unauthorized
        if (userId == null || userId.isBlank()) {
            throw new UnauthorizedException("Missing X-User-Id header");
        } // ends: if
        return appUserRepository.findById(userId.trim())
                .orElseThrow(() -> new UnauthorizedException("Unknown user: " + userId));
    } // ends: authenticate

    /**
     * Authenticates the caller and verifies they hold the required {@link UserRole}.
     *
     * @param userId raw {@code X-User-Id} header value
     * @param requiredRole role required for the operation
     * @return authenticated {@link AppUser} holding {@code requiredRole}
     */
    @Transactional(readOnly = true)
    public AppUser requireRole(String userId, UserRole requiredRole) {
        AppUser user = authenticate(userId);
        // Reject callers lacking the required role with 403 Forbidden
        if (user.getRole() != requiredRole) {
            throw new ForbiddenException(
                    "User '" + user.getUserId() + "' with role " + user.getRole()
                            + " is not authorized; required role: " + requiredRole);
        } // ends: if
        return user;
    } // ends: requireRole
} // ends: class
