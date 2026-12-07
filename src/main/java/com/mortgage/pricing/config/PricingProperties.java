package com.mortgage.pricing.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed configuration properties bound from {@code app.pricing.*} (populated via GitOps YAML overrides).
 *
 * @param maxDiscountBps maximum allowed interest-rate discount in basis points (defaults to 250 if non-positive)
 * @param standardBandMaxBps upper bound for standard retention advisory band (defaults to 50 if non-positive)
 * @param elevatedBandMaxBps upper bound for elevated review advisory band (defaults to 125 if non-positive)
 */
@ConfigurationProperties(prefix = "app.pricing")
public record PricingProperties(
        int maxDiscountBps,
        int standardBandMaxBps,
        int elevatedBandMaxBps
) {

    /** Compact constructor enforcing positive defaults when optional config keys are omitted. */
    public PricingProperties {
        if (maxDiscountBps <= 0) {
            maxDiscountBps = 250;
        } // ends: if
        if (standardBandMaxBps <= 0) {
            standardBandMaxBps = 50;
        } // ends: if
        if (elevatedBandMaxBps <= 0) {
            elevatedBandMaxBps = 125;
        } // ends: if
    } // ends: compact constructor
} // ends: record
