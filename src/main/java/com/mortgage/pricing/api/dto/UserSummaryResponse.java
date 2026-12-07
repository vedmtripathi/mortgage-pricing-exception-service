package com.mortgage.pricing.api.dto;

import com.mortgage.pricing.domain.AppUser;
import com.mortgage.pricing.domain.UserRole;

/**
 * Summary representation of a seeded internal user and role.
 *
 * @param userId unique user identifier
 * @param displayName human-readable display name
 * @param role assigned authorization role
 */
public record UserSummaryResponse(
        String userId,
        String displayName,
        UserRole role
) {

    /**
     * Maps an {@link AppUser} entity to a summary DTO.
     *
     * @param user persisted user entity
     * @return mapped user summary record
     */
    public static UserSummaryResponse from(AppUser user) {
        return new UserSummaryResponse(user.getUserId(), user.getDisplayName(), user.getRole());
    } // ends: from
} // ends: record
