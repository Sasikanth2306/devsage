package com.devsage;

import com.devsage.support.FakeAiConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end test against real MySQL and PostgreSQL+pgvector containers: auth, async ingestion, hybrid retrieval,
 * document-level authorization, citations, feedback and the troubleshooting workflow.
 */
@SpringBootTest(properties = {
        "spring.ai.model.chat=none",
        "spring.ai.model.embedding=none",
        "devsage.bootstrap.admin-password=",
        "devsage.bootstrap.seed-sample-data=false",
        "devsage.ingestion.sweep-interval=1s",
        "devsage.retrieval.min-similarity=0.30",
        "devsage.retrieval.keyword-supported-similarity=0.10"
})
@AutoConfigureMockMvc
@Import(FakeAiConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class DevSageIntegrationTest {

    @Container
    static MySQLContainer mysql = new MySQLContainer(DockerImageName.parse("mysql:8.4"));

    @Container
    static PostgreSQLContainer pgvector = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void datasources(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", mysql::getJdbcUrl);
        r.add("spring.datasource.username", mysql::getUsername);
        r.add("spring.datasource.password", mysql::getPassword);
        r.add("devsage.vector.datasource.url", pgvector::getJdbcUrl);
        r.add("devsage.vector.datasource.username", pgvector::getUsername);
        r.add("devsage.vector.datasource.password", pgvector::getPassword);
        r.add("devsage.storage.path", () -> System.getProperty("java.io.tmpdir") + "/devsage-it-" + UUID.randomUUID());
    }

    @Autowired MockMvc mvc;
    @Autowired JsonMapper json;

    String alice;
    String bob;

    @BeforeEach
    void users() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        alice = register("alice" + suffix, "payments");
        bob = register("bob" + suffix, "identity");
    }

    @Test
    void privateDocumentIsRetrievableOnlyByItsOwner() throws Exception {
        long docId = upload(alice, "zebra-runbook.md", """
                # Zebra Gateway Runbook

                When the zebra-gateway returns HTTP 503 after a deployment, check the readiness probe at
                /actuator/health/readiness and roll back with deployctl rollback zebra-gateway --to previous.
                """, "PRIVATE");
        awaitReady(alice, docId);

        // Owner gets a grounded, cited answer.
        long aliceConv = conversation(alice);
        JsonNode answer = ask(alice, aliceConv, "zebra-gateway returns HTTP 503 after deployment, what should I check?");
        assertThat(answer.get("grounded").asBoolean()).isTrue();
        assertThat(answer.get("sources")).anySatisfy(s -> {
            assertThat(s.get("title").asString()).isEqualTo("Zebra Gateway Runbook");
            assertThat(s.get("cited").asBoolean()).isTrue();
        });
        assertThat(answer.get("followUps")).hasSize(2);

        // Another user asking the same question gets nothing from the private document.
        FakeAiConfig.SYSTEM_PROMPTS.clear();
        long bobConv = conversation(bob);
        JsonNode bobAnswer = ask(bob, bobConv, "zebra-gateway returns HTTP 503 after deployment, what should I check?");
        assertThat(bobAnswer.get("grounded").asBoolean()).isFalse();
        assertThat(bobAnswer.get("sources")).isEmpty();
        assertThat(FakeAiConfig.SYSTEM_PROMPTS).noneMatch(p -> p.contains("zebra-gateway"));

        // And cannot see it in the list or fetch it directly.
        JsonNode bobDocs = getJson(bob, "/api/v1/documents");
        assertThat(bobDocs).noneMatch(d -> d.get("id").asLong() == docId);
        mvc.perform(authGet("/api/v1/documents/" + docId, bob)).andExpect(status().isNotFound());
    }

    @Test
    void duplicateUploadIsRejected() throws Exception {
        upload(alice, "dup.md", "# Dup\n\nSome duplicated runbook content about caches.", "PRIVATE");
        mvc.perform(multipart("/api/v1/documents")
                        .file(new MockMultipartFile("file", "dup-again.md", "text/markdown",
                                "# Dup\n\nSome duplicated runbook content about caches.".getBytes(StandardCharsets.UTF_8)))
                        .param("visibility", "PRIVATE")
                        .header("Authorization", "Bearer " + alice))
                .andExpect(status().isConflict());
    }

    @Test
    void unrelatedQuestionGetsTheNoGuessFallback() throws Exception {
        long conv = conversation(alice);
        JsonNode answer = ask(alice, conv, "qwertyuiop asdfghjkl zxcvbnm");
        assertThat(answer.get("grounded").asBoolean()).isFalse();
        assertThat(answer.get("content").asString()).contains("won't guess");
    }

    @Test
    void feedbackIsRecordedOncePerAnswer() throws Exception {
        long conv = conversation(alice);
        long messageId = ask(alice, conv, "anything at all").get("id").asLong();
        String body = json.writeValueAsString(Map.of("messageId", messageId, "rating", "DOWN", "reason", "INCOMPLETE"));
        mvc.perform(post("/api/v1/feedback").contentType(MediaType.APPLICATION_JSON).content(body)
                .header("Authorization", "Bearer " + alice)).andExpect(status().isCreated());
        mvc.perform(post("/api/v1/feedback").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("messageId", messageId, "rating", "UP")))
                .header("Authorization", "Bearer " + alice)).andExpect(status().isCreated());

        JsonNode history = getJson(alice, "/api/v1/conversations/" + conv + "/messages");
        assertThat(history.get(1).get("myRating").asInt()).isEqualTo(1);

        // Someone else cannot rate Alice's answer.
        mvc.perform(post("/api/v1/feedback").contentType(MediaType.APPLICATION_JSON).content(body)
                .header("Authorization", "Bearer " + bob)).andExpect(status().isNotFound());
    }

    @Test
    void resolvedIncidentsFeedTheTroubleshootingWorkflow() throws Exception {
        JsonNode incident = postJson(alice, "/api/v1/incidents", Map.of(
                "title", "Ledger service 503s after release",
                "service", "ledger-service",
                "severity", "SEV1",
                "errorMessage", "HTTP 503 Service Unavailable ledger-service after deployment",
                "visibility", "ORGANIZATION"), 201);
        long id = incident.get("id").asLong();

        // Resolving requires a resolution.
        mvc.perform(patch("/api/v1/incidents/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"RESOLVED\"}").header("Authorization", "Bearer " + alice))
                .andExpect(status().isBadRequest());
        postJson(alice, "/api/v1/incidents/" + id, Map.of(
                "rootCause", "Missing LEDGER_DB_URL in config map",
                "resolution", "Rolled back ledger-service, added LEDGER_DB_URL, redeployed",
                "status", "RESOLVED"), 200, "PATCH");

        JsonNode plan = postJson(bob, "/api/v1/troubleshoot", Map.of(
                "errorMessage", "ledger-service HTTP 503 Service Unavailable after deployment",
                "service", "ledger-service"), 200);
        assertThat(plan.get("grounded").asBoolean()).isTrue();
        assertThat(plan.get("similarIncidents")).anySatisfy(s -> assertThat(s.get("id").asLong()).isEqualTo(id));
        // Invented citation 99 is dropped.
        assertThat(plan.get("steps").get(0).get("citations")).hasSize(1);
    }

    @Test
    void adminEndpointsRequireAdminRole() throws Exception {
        mvc.perform(authGet("/api/v1/admin/feedback/summary", alice)).andExpect(status().isForbidden());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/documents")).andExpect(status().isUnauthorized());
    }

    @Test
    void malformedJsonIsABadRequest() throws Exception {
        mvc.perform(post("/api/v1/feedback").contentType(MediaType.APPLICATION_JSON)
                .content("{\"messageId\": {{messageId}}}").header("Authorization", "Bearer " + alice))
                .andExpect(status().isBadRequest());
    }

    // --- helpers ---

    String register(String username, String team) throws Exception {
        JsonNode res = postJson(null, "/api/v1/auth/register", Map.of("username", username,
                "email", username + "@example.com", "password", "correct-horse-battery", "team", team), 201);
        return res.get("token").asString();
    }

    long upload(String token, String filename, String content, String visibility) throws Exception {
        MvcResult res = mvc.perform(multipart("/api/v1/documents")
                        .file(new MockMultipartFile("file", filename, "text/markdown", content.getBytes(StandardCharsets.UTF_8)))
                        .param("visibility", visibility)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isAccepted())
                .andReturn();
        return json.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    void awaitReady(String token, long docId) throws Exception {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(30));
        while (Instant.now().isBefore(deadline)) {
            String status = getJson(token, "/api/v1/documents/" + docId + "/status").get("status").asString();
            if ("READY".equals(status)) return;
            assertThat(status).isNotEqualTo("FAILED");
            Thread.sleep(250);
        }
        throw new AssertionError("Document " + docId + " was not processed in time");
    }

    long conversation(String token) throws Exception {
        return postJson(token, "/api/v1/conversations", Map.of(), 201).get("id").asLong();
    }

    JsonNode ask(String token, long conversationId, String question) throws Exception {
        return postJson(token, "/api/v1/conversations/" + conversationId + "/messages",
                Map.of("content", question), 200).get("answer");
    }

    JsonNode getJson(String token, String path) throws Exception {
        MvcResult res = mvc.perform(authGet(path, token)).andExpect(status().isOk()).andReturn();
        return json.readTree(res.getResponse().getContentAsString());
    }

    static org.springframework.test.web.servlet.RequestBuilder authGet(String path, String token) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path).header("Authorization", "Bearer " + token);
    }

    JsonNode postJson(String token, String path, Map<String, ?> body, int expected) throws Exception {
        return postJson(token, path, body, expected, "POST");
    }

    JsonNode postJson(String token, String path, Map<String, ?> body, int expected, String method) throws Exception {
        var req = ("PATCH".equals(method) ? patch(path) : post(path))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        MvcResult res = mvc.perform(req).andExpect(status().is(expected)).andReturn();
        return json.readTree(res.getResponse().getContentAsString());
    }
}
