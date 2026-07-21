package de.goaldone.backend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import de.goaldone.backend.SharedWiremockSetup;
import de.goaldone.backend.repository.OrganizationRepository;
import de.goaldone.backend.repository.TaskRepository;
import de.goaldone.backend.repository.UserAccountRepository;
import de.goaldone.backend.repository.UserIdentityRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:8099"
})
@ActiveProfiles("local")
class TaskRequestBodyNegativeIntegrationTest {

    private static final WireMockServer wireMockServer = SharedWiremockSetup.getSharedWireMockServer();

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private UserIdentityRepository userIdentityRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private TaskRepository taskRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private Jwt testJwt;
    private UUID testAccountId;

    @BeforeEach
    void setUp() throws Exception {
        if (!wireMockServer.isRunning()) {
            wireMockServer.start();
        }

        wireMockServer.resetAll();

        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();

        taskRepository.deleteAll();
        userAccountRepository.deleteAll();
        userIdentityRepository.deleteAll();
        organizationRepository.deleteAll();

        testJwt = buildJwt(
                "task-user",
                "task@example.com",
                "Task",
                "User",
                "org-it",
                "Test Org"
        );

        mockMvc.perform(get("/users/accounts")
                        .with(jwt().jwt(testJwt)))
                .andExpect(status().isOk());

        testAccountId = userAccountRepository.findByZitadelSub("task-user")
                .orElseThrow()
                .getId();
    }

    @Test
    void createTask_missingTitle_returns400AndDoesNotPersist() throws Exception {
        Map<String, Object> body = Map.of(
                "accountId", testAccountId,
                "duration", 60,
                "status", "OPEN",
                "cognitiveLoad", "LOW"
        );

        mockMvc.perform(post("/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body))
                        .with(jwt().jwt(testJwt)))
                .andExpect(status().isBadRequest());

        assertEquals(0, taskRepository.count());
    }

    @Test
    void createTask_invalidEnumValue_returns400AndDoesNotPersist() throws Exception {
        Map<String, Object> body = Map.of(
                "accountId", testAccountId,
                "title", "Manipulierter Status",
                "duration", 60,
                "status", "ARCHIVED_BY_CLIENT",
                "cognitiveLoad", "LOW"
        );

        mockMvc.perform(post("/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body))
                        .with(jwt().jwt(testJwt)))
                .andExpect(status().isBadRequest());

        assertEquals(0, taskRepository.count());
    }

    @Test
    void createTask_wrongDurationType_returns400AndDoesNotPersist() throws Exception {
        Map<String, Object> body = Map.of(
                "accountId", testAccountId,
                "title", "Falscher Datentyp",
                "duration", "not-a-number",
                "status", "OPEN",
                "cognitiveLoad", "LOW"
        );

        mockMvc.perform(post("/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body))
                        .with(jwt().jwt(testJwt)))
                .andExpect(status().isBadRequest());

        assertEquals(0, taskRepository.count());
    }

    @Test
    void createTask_malformedJson_returns400AndDoesNotPersist() throws Exception {
        String malformedJson = "{ \"title\": \"Kaputter Body\", \"duration\": 60, ";

        mockMvc.perform(post("/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(malformedJson)
                        .with(jwt().jwt(testJwt)))
                .andExpect(status().isBadRequest());

        assertEquals(0, taskRepository.count());
    }

    private Jwt buildJwt(String sub, String email, String givenName, String familyName,
                         String zitadelOrgId, String orgName) {
        Map<String, Object> rolesClaim = new HashMap<>();
        rolesClaim.put("admin", Map.of());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(sub)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .issuer("http://localhost:8080")
                .claim("email", email)
                .claim("given_name", givenName)
                .claim("family_name", familyName)
                .claim("urn:zitadel:iam:user:resourceowner:id", zitadelOrgId)
                .claim("urn:zitadel:iam:user:resourceowner:name", orgName)
                .claim("urn:zitadel:iam:org:project:roles", rolesClaim)
                .build();

        return Jwt.withTokenValue("token")
                .claims(c -> c.putAll(claims.getClaims()))
                .headers(h -> h.put("alg", "HS256"))
                .build();
    }
}