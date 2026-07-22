package de.goaldone.backend.controller;

import de.goaldone.backend.client.ZitadelManagementClient;
import de.goaldone.backend.entity.OrganizationEntity;
import de.goaldone.backend.entity.UserAccountEntity;
import de.goaldone.backend.entity.UserIdentityEntity;
import de.goaldone.backend.model.AccountUpdateRequest;
import de.goaldone.backend.model.MemberRole;
import de.goaldone.backend.repository.OrganizationRepository;
import de.goaldone.backend.repository.UserAccountRepository;
import de.goaldone.backend.repository.UserIdentityRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:8080",
        "zitadel.goaldone.project-id=project-1",
        "zitadel.goaldone.org-id=root-org"
})
@ActiveProfiles("local")
class UserAccountsUnknownFieldsIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private UserIdentityRepository userIdentityRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @MockitoBean
    private ZitadelManagementClient zitadelManagementClient;

    private MockMvc mockMvc;
    private UUID orgId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();

        userAccountRepository.deleteAll();
        userIdentityRepository.deleteAll();
        organizationRepository.deleteAll();

        OrganizationEntity organization = new OrganizationEntity();
        orgId = UUID.randomUUID();
        organization.setId(orgId);
        organization.setName("Test Organization");
        organization.setZitadelOrgId("zitadel-org-1");
        organization.setCreatedAt(Instant.now());

        organizationRepository.save(organization);
    }

    @Test
    void updateAccount_unknownServerControlledFields_returns400() throws Exception {
        String sub = "owner-sub";
        UserAccountEntity account = seedAccount(sub);

        String body = """
            {
              "firstName": "Manipulated",
              "lastName": "User",
              "email": "manipulated@example.com",
              "accountId": "%s",
              "organizationId": "%s",
              "roles": ["SUPER_ADMIN"],
              "createdAt": "2026-01-01T00:00:00Z"
            }
            """.formatted(UUID.randomUUID(), UUID.randomUUID());

        // Der Request enthält zusätzliche Felder, die nicht zum AccountUpdateRequest gehören.
        mockMvc.perform(
                        MockMvcRequestBuilders.patch("/users/accounts/{accountId}", account.getId())
                                .with(jwtWithAuthorities(sub))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body)
                )
                .andExpect(status().isBadRequest());

        // Die manipulierten Zusatzfelder dürfen nicht bis zur Update-Logik gelangen.
        verify(zitadelManagementClient, never())
                .updateUser(anyString(), any(AccountUpdateRequest.class));
    }

    private UserAccountEntity seedAccount(String sub) {
        UserIdentityEntity identity = new UserIdentityEntity();
        UUID identityId = UUID.randomUUID();
        identity.setId(identityId);
        identity.setCreatedAt(Instant.now());

        userIdentityRepository.save(identity);

        UserAccountEntity account = new UserAccountEntity();
        account.setId(UUID.randomUUID());
        account.setZitadelSub(sub);
        account.setUserIdentityId(identityId);
        account.setOrganizationId(orgId);
        account.setCreatedAt(Instant.now());

        userAccountRepository.save(account);

        // Stubs für die Account-Aufbereitung im Backend.
        when(zitadelManagementClient.getUserGrantRoles(anyString(), anyString(), anyString()))
                .thenReturn(List.of("COMPANY_ADMIN"));

        when(zitadelManagementClient.getUser(anyString()))
                .thenReturn(Optional.empty());

        when(zitadelManagementClient.listUsersWithTheirRoles(anyString(), anyString()))
                .thenReturn(java.util.Map.of(
                        "admin-sub-1", List.of(MemberRole.COMPANY_ADMIN),
                        "admin-sub-2", List.of(MemberRole.COMPANY_ADMIN)
                ));

        return account;
    }

    private RequestPostProcessor jwtWithAuthorities(String sub) {
        return jwt()
                .jwt(j -> j.subject(sub))
                .authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }
}