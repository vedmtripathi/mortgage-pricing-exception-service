package com.mortgage.pricing.api;

import com.mortgage.pricing.api.dto.UserSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * REST API contract and OpenAPI specification for listing seeded internal users.
 */
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "List seeded internal users and their roles")
public interface UserApi {

    /**
     * Lists all seeded internal users so local UI/clients can select an {@code X-User-Id} persona.
     *
     * @return {@code 200 OK} with sorted user summaries
     */
    @GetMapping
    @Operation(summary = "List seeded internal users")
    @ApiResponse(responseCode = "200", description = "Seeded users retrieved")
    ResponseEntity<List<UserSummaryResponse>> listUsers();
} // ends: interface
