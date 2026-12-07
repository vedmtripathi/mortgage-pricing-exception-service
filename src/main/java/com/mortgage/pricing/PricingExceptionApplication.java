package com.mortgage.pricing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Spring Boot application entry point for the Mortgage Pricing Exception Service.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class PricingExceptionApplication {

    /**
     * Launches the Spring Boot application.
     *
     * @param args CLI arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(PricingExceptionApplication.class, args);
    } // ends: main
} // ends: class
