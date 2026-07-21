package de.goaldone.backend.controller;

import de.goaldone.backend.client.ZitadelManagementClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:8099",
        "zitadel.goaldone.project-id=project-1",
        "zitadel.goaldone.org-id=root-org"
})
@ActiveProfiles("local")
class AuthenticationNegativeIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private ZitadelManagementClient zitadelManagementClient;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void protectedEndpoint_invalidBearerToken_returns401() throws Exception {
        when(jwtDecoder.decode("invalid-token"))
                .thenThrow(new BadJwtException("Invalid token"));

        mockMvc.perform(get("/users/accounts")
                        .header("Authorization", "Bearer invalid-token"))

                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_expiredBearerToken_returns401() throws Exception {
        OAuth2Error expiredTokenError = new OAuth2Error(
                "invalid_token",
                "Token expired",
                null
        );

        when(jwtDecoder.decode("expired-token"))
                .thenThrow(new JwtValidationException(
                        "Token expired",
                        List.of(expiredTokenError)
                ));

        mockMvc.perform(get("/users/accounts")
                        .header("Authorization", "Bearer expired-token"))

                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_manipulatedBearerToken_returns401() throws Exception {
        String manipulatedToken = "header.payload.manipulated-signature";
        when(jwtDecoder.decode(manipulatedToken))
                .thenThrow(new BadJwtException("Invalid signature"));

        mockMvc.perform(get("/users/accounts")
                        .header("Authorization", "Bearer " + manipulatedToken))

                .andExpect(status().isUnauthorized());
    }
}