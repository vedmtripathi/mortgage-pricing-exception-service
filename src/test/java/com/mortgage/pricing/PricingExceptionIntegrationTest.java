package com.mortgage.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mortgage.pricing.config.PricingProperties;
import com.mortgage.pricing.repository.PricingExceptionRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class PricingExceptionIntegrationTest {

    private static final String USER_HEADER = "X-User-Id";
    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final String SEEDED_PENDING_ID = "11111111-1111-1111-1111-111111111101";
    private static final String SEEDED_APPROVED_ID = "11111111-1111-1111-1111-111111111102";
    private static final String SEEDED_DECLINED_ID = "11111111-1111-1111-1111-111111111103";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PricingExceptionRequestRepository requestRepository;

    @Autowired
    private PricingProperties pricingProperties;

    @BeforeEach
    void resetNonSeededRows() {
        String seededIds = "'" + SEEDED_PENDING_ID + "','" + SEEDED_APPROVED_ID + "','" + SEEDED_DECLINED_ID + "'";
        jdbcTemplate.update("DELETE FROM idempotency_records");
        jdbcTemplate.update("DELETE FROM pricing_exception_history WHERE request_id NOT IN (" + seededIds + ")");
        jdbcTemplate.update("DELETE FROM pricing_exception_requests WHERE id NOT IN (" + seededIds + ")");
    }

    @Test
    void happyPathCreateApproveAndFetchApprovedDiscount() throws Exception {
        String createBody = """
                {
                  "applicationId": "APP-1001",
                  "requestedDiscountBps": 45,
                  "reason": "Retention offer for multi-product customer"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/pricing-exceptions")
                        .header(USER_HEADER, "rm.anna")
                        .header(IDEMPOTENCY_HEADER, "idem-happy-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(header().string("ETag", "\"1\""))
                .andExpect(jsonPath("$.applicationId").value("APP-1001"))
                .andExpect(jsonPath("$.requestedDiscountBps").value(45))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.version").value(1))
                .andReturn();

        String requestId = readField(createResult, "id");

        String decisionBody = """
                {
                  "decision": "APPROVED",
                  "expectedVersion": 1,
                  "comment": "LTV and income verified"
                }
                """;

        mockMvc.perform(post("/api/v1/pricing-exceptions/{id}/decision", requestId)
                        .header(USER_HEADER, "reviewer.erik")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(decisionBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.decidedBy").value("reviewer.erik"))
                .andExpect(jsonPath("$.decisionComment").value("LTV and income verified"));

        mockMvc.perform(get("/api/v1/applications/{applicationId}/approved-discount", "APP-1001")
                        .header(USER_HEADER, "viewer.sara"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationId").value("APP-1001"))
                .andExpect(jsonPath("$.approvedDiscountBps").value(45))
                .andExpect(jsonPath("$.requestId").value(requestId))
                .andExpect(jsonPath("$.decidedBy").value("reviewer.erik"))
                .andExpect(jsonPath("$.approvedAt").isNotEmpty());
    }

    @Test
    void idempotencyReplayReturnsOriginalAndPayloadMismatchReturnsConflict() throws Exception {
        long countBefore = requestRepository.count();

        String payload = """
                {
                  "applicationId": "APP-1003",
                  "requestedDiscountBps": 60,
                  "reason": "Matched external bank quote"
                }
                """;

        MvcResult first = mockMvc.perform(post("/api/v1/pricing-exceptions")
                        .header(USER_HEADER, "rm.anna")
                        .header(IDEMPOTENCY_HEADER, "idem-replay-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn();

        String firstId = readField(first, "id");

        MvcResult replay = mockMvc.perform(post("/api/v1/pricing-exceptions")
                        .header(USER_HEADER, "rm.anna")
                        .header(IDEMPOTENCY_HEADER, "idem-replay-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(firstId))
                .andExpect(jsonPath("$.requestedDiscountBps").value(60))
                .andReturn();

        assertThat(readField(replay, "id")).isEqualTo(firstId);
        assertThat(requestRepository.count()).isEqualTo(countBefore + 1);

        String differentPayload = """
                {
                  "applicationId": "APP-1003",
                  "requestedDiscountBps": 75,
                  "reason": "Matched external bank quote"
                }
                """;

        mockMvc.perform(post("/api/v1/pricing-exceptions")
                        .header(USER_HEADER, "rm.anna")
                        .header(IDEMPOTENCY_HEADER, "idem-replay-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(differentPayload))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(requestRepository.count()).isEqualTo(countBefore + 1);
    }

    @Test
    void pendingRevisionIncrementsVersionAndStaleDecisionReturnsConflict() throws Exception {
        String requestId = createRequest("APP-1001", 30, "Initial discount request", "idem-stale-1");

        String reviseBody = """
                {
                  "requestedDiscountBps": 55,
                  "reason": "Updated after competitor counter-offer",
                  "expectedVersion": 1
                }
                """;

        mockMvc.perform(put("/api/v1/pricing-exceptions/{id}", requestId)
                        .header(USER_HEADER, "rm.anna")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviseBody))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"2\""))
                .andExpect(jsonPath("$.requestedDiscountBps").value(55))
                .andExpect(jsonPath("$.version").value(2));

        String staleDecision = """
                {
                  "decision": "APPROVED",
                  "expectedVersion": 1,
                  "comment": "Approving stale version"
                }
                """;

        mockMvc.perform(post("/api/v1/pricing-exceptions/{id}/decision", requestId)
                        .header(USER_HEADER, "reviewer.erik")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(staleDecision))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(get("/api/v1/pricing-exceptions/{id}", requestId)
                        .header(USER_HEADER, "reviewer.erik"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.version").value(2));
    }

    @Test
    void approvedAndDeclinedRequestsAreImmutable() throws Exception {
        String reviseBody = """
                {
                  "requestedDiscountBps": 25,
                  "reason": "Attempted post-decision edit"
                }
                """;
        String redecideBody = """
                {
                  "decision": "DECLINED",
                  "expectedVersion": 2,
                  "comment": "Attempted re-decision"
                }
                """;

        mockMvc.perform(put("/api/v1/pricing-exceptions/{id}", SEEDED_APPROVED_ID)
                        .header(USER_HEADER, "rm.anna")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviseBody))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(post("/api/v1/pricing-exceptions/{id}/decision", SEEDED_APPROVED_ID)
                        .header(USER_HEADER, "reviewer.erik")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(redecideBody))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(put("/api/v1/pricing-exceptions/{id}", SEEDED_DECLINED_ID)
                        .header(USER_HEADER, "rm.anna")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviseBody))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(post("/api/v1/pricing-exceptions/{id}/decision", SEEDED_DECLINED_ID)
                        .header(USER_HEADER, "reviewer.erik")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "APPROVED",
                                  "expectedVersion": 1,
                                  "comment": "Attempted flip after decline"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void roleAuthorizationAndAppendOnlyAuditHistory() throws Exception {
        mockMvc.perform(post("/api/v1/pricing-exceptions")
                        .header(USER_HEADER, "reviewer.erik")
                        .header(IDEMPOTENCY_HEADER, "idem-forbidden-create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "applicationId": "APP-1001",
                                  "requestedDiscountBps": 20,
                                  "reason": "Reviewer should not create"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        String requestId = createRequest("APP-1003", 40, "Initial quote match", "idem-audit-1");

        mockMvc.perform(put("/api/v1/pricing-exceptions/{id}", requestId)
                        .header(USER_HEADER, "reviewer.erik")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "requestedDiscountBps": 45,
                                  "reason": "Reviewer should not revise"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(post("/api/v1/pricing-exceptions/{id}/decision", requestId)
                        .header(USER_HEADER, "rm.anna")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "APPROVED",
                                  "expectedVersion": 1,
                                  "comment": "RM should not self-approve"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(put("/api/v1/pricing-exceptions/{id}", requestId)
                        .header(USER_HEADER, "rm.anna")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "requestedDiscountBps": 50,
                                  "reason": "Revised after client confirmation"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2));

        mockMvc.perform(post("/api/v1/pricing-exceptions/{id}/decision", requestId)
                        .header(USER_HEADER, "reviewer.erik")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "APPROVED",
                                  "expectedVersion": 2,
                                  "comment": "Approved revised discount"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(get("/api/v1/pricing-exceptions/{id}/history", requestId)
                        .header(USER_HEADER, "viewer.sara"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].eventType").value("CREATED"))
                .andExpect(jsonPath("$[0].actorId").value("rm.anna"))
                .andExpect(jsonPath("$[0].actorRole").value("RM"))
                .andExpect(jsonPath("$[0].version").value(1))
                .andExpect(jsonPath("$[0].discountBps").value(40))
                .andExpect(jsonPath("$[0].timestamp").isNotEmpty())
                .andExpect(jsonPath("$[1].eventType").value("REVISED"))
                .andExpect(jsonPath("$[1].actorId").value("rm.anna"))
                .andExpect(jsonPath("$[1].actorRole").value("RM"))
                .andExpect(jsonPath("$[1].version").value(2))
                .andExpect(jsonPath("$[1].discountBps").value(50))
                .andExpect(jsonPath("$[1].timestamp").isNotEmpty())
                .andExpect(jsonPath("$[2].eventType").value("APPROVED"))
                .andExpect(jsonPath("$[2].actorId").value("reviewer.erik"))
                .andExpect(jsonPath("$[2].actorRole").value("REVIEWER"))
                .andExpect(jsonPath("$[2].version").value(2))
                .andExpect(jsonPath("$[2].discountBps").value(50))
                .andExpect(jsonPath("$[2].timestamp").isNotEmpty());
    }

    @Test
    void advisoryAssessmentIsReadOnlyAndPolicyGrounded() throws Exception {
        mockMvc.perform(get("/api/v1/pricing-exceptions/{id}/advisory", SEEDED_PENDING_ID)
                        .header(USER_HEADER, "reviewer.erik"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value(SEEDED_PENDING_ID))
                .andExpect(jsonPath("$.applicationId").value("APP-1001"))
                .andExpect(jsonPath("$.requestedDiscountBps").value(35))
                .andExpect(jsonPath("$.baseRateBps").value(425))
                .andExpect(jsonPath("$.effectiveRateBps").value(390))
                .andExpect(jsonPath("$.policyBand").value("STANDARD_RETENTION_BAND"))
                .andExpect(jsonPath("$.recommendation").value("FAVORABLE_FOR_APPROVAL"))
                .andExpect(jsonPath("$.precedentRequestId").value(SEEDED_APPROVED_ID))
                .andExpect(jsonPath("$.advisoryOnly").value(true))
                .andExpect(jsonPath("$.requiresHumanReviewer").value(true));

        String highRiskId = createRequest("APP-1003", 175, "Aggressive rate match", "idem-advisory-high");
        mockMvc.perform(get("/api/v1/pricing-exceptions/{id}/advisory", highRiskId)
                        .header(USER_HEADER, "reviewer.erik"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policyBand").value("HIGH_MARGIN_IMPACT_BAND"))
                .andExpect(jsonPath("$.recommendation").value("LIKELY_DECLINE_UNLESS_ESCALATED"))
                .andExpect(jsonPath("$.precedentRequestId").value(SEEDED_DECLINED_ID))
                .andExpect(jsonPath("$.advisoryOnly").value(true));

        mockMvc.perform(get("/api/v1/pricing-exceptions/{id}", highRiskId)
                        .header(USER_HEADER, "viewer.sara"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void assistantQueryAndCalendarDownloadWorkWithoutExternalKeys() throws Exception {
        mockMvc.perform(post("/api/v1/assistant/query")
                        .header(USER_HEADER, "reviewer.erik")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "query": "Schedule a review for APP-1001"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("SCHEDULE_REVIEW"))
                .andExpect(jsonPath("$.referencedApplicationId").value("APP-1001"))
                .andExpect(jsonPath("$.calendarUrl").value("/api/v1/assistant/calendar.ics?applicationId=APP-1001"))
                .andExpect(jsonPath("$.advisoryOnly").value(true));

        MvcResult icsResult = mockMvc.perform(get("/api/v1/assistant/calendar.ics")
                        .param("applicationId", "APP-1001")
                        .header(USER_HEADER, "reviewer.erik"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/calendar"))
                .andReturn();

        assertThat(icsResult.getResponse().getContentAsString())
                .contains("BEGIN:VCALENDAR", "BEGIN:VEVENT", "APP-1001");

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/pricing-exceptions'].post.summary")
                        .value("Create a pricing exception request (RM only, idempotent)"))
                .andExpect(jsonPath("$.paths['/api/v1/assistant/query'].post.summary")
                        .value("Ask the read-only pricing copilot a question (supports talk-back voice UI)"));

        assertThat(pricingProperties.maxDiscountBps()).isEqualTo(250);
        assertThat(pricingProperties.standardBandMaxBps()).isEqualTo(50);
        assertThat(pricingProperties.elevatedBandMaxBps()).isEqualTo(125);

        mockMvc.perform(get("/runbook.html"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/images/pricing-architecture-napkin.png"))
                .andExpect(status().isOk());
    }

    private String createRequest(String applicationId, int discountBps, String reason, String idempotencyKey)
            throws Exception {
        String body = """
                {
                  "applicationId": "%s",
                  "requestedDiscountBps": %d,
                  "reason": "%s"
                }
                """.formatted(applicationId, discountBps, reason);

        MvcResult result = mockMvc.perform(post("/api/v1/pricing-exceptions")
                        .header(USER_HEADER, "rm.anna")
                        .header(IDEMPOTENCY_HEADER, idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        return readField(result, "id");
    }

    private String readField(MvcResult result, String field) throws Exception {
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get(field).asText();
    }
}
