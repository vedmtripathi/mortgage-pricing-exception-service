package com.mortgage.pricing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * JPA entity representing an internal user persisted in {@code app_users}.
 * JPA entities must be non-final classes with a no-arg constructor and cannot be Java records.
 */
@Entity
@Table(name = "app_users")
public class AppUser {

    @Id
    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 32)
    private UserRole role;

    /** Default constructor required by JPA. */
    protected AppUser() {
    } // ends: constructor

    /**
     * Creates a new internal user entity.
     *
     * @param userId unique user identifier
     * @param displayName human-readable display name
     * @param role authorization role assigned to the user
     */
    public AppUser(String userId, String displayName, UserRole role) {
        this.userId = userId;
        this.displayName = displayName;
        this.role = role;
    } // ends: constructor

    /** @return unique user identifier */
    public String getUserId() {
        return userId;
    } // ends: getUserId

    /** @return human-readable display name */
    public String getDisplayName() {
        return displayName;
    } // ends: getDisplayName

    /** @return user authorization role */
    public UserRole getRole() {
        return role;
    } // ends: getRole
} // ends: class
