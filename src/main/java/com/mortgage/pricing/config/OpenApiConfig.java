package com.mortgage.pricing.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Springdoc OpenAPI configuration registering service title, version, and description metadata.
 */
@Configuration
public class OpenApiConfig {

    /**
     * Builds the OpenAPI specification bean rendered by Swagger UI.
     *
     * @return configured {@link OpenAPI} metadata descriptor
     */
    @Bean
    public OpenAPI pricingExceptionOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Mortgage Pricing Exception Service API")
                        .version("v1")
                        .description("Internal API for requesting, revising, reviewing, and auditing mortgage interest-rate discount exceptions."));
    } // ends: pricingExceptionOpenApi
} // ends: class
