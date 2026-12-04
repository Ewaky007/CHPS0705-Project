package com.thornes.kapture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.thornes.kapture.model.RoleUtilisateur;
import com.thornes.kapture.repository.UtilisateurRepository;
import jakarta.servlet.http.Cookie;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "kapture.admin.username=auth-test-admin",
        "kapture.admin.password=Test-Only-Password-123!"
})
class AdminAuthenticationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UtilisateurRepository utilisateurs;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void protectedAdminRoutesRejectAnonymousRequests() throws Exception {
        mockMvc.perform(get("/api/v1/admin/scenarios"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "USER")
    void protectedAdminRoutesRejectNonAdminUsers() throws Exception {
        mockMvc.perform(get("/api/v1/admin/scenarios"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void administratorsCanAccessAdminRoutes() throws Exception {
        mockMvc.perform(get("/api/v1/admin/scenarios"))
                .andExpect(status().isOk());
    }

    @Test
    void bootstrapStoresOnlyAnEncodedPassword() {
        var administrator = utilisateurs.findById("auth-test-admin").orElseThrow();
        assertThat(administrator.getRole()).isEqualTo(RoleUtilisateur.ADMIN);
        assertThat(administrator.getPasswordHash()).isNotEqualTo("Test-Only-Password-123!");
        assertThat(passwordEncoder.matches("Test-Only-Password-123!", administrator.getPasswordHash())).isTrue();
    }

    @Test
    void loginCreatesASessionAndAllowsTheAdministratorToReturnToTheApi() throws Exception {
        var csrfResult = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        String csrfBody = csrfResult.getResponse().getContentAsString();
        Matcher tokenMatcher = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(csrfBody);
        assertThat(tokenMatcher.find()).isTrue();
        String token = tokenMatcher.group(1);
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(csrfCookie).isNotNull();

        var loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrfCookie)
                        .header("X-XSRF-TOKEN", token)
                        .contentType("application/json")
                        .content("""
                                {"username":"auth-test-admin","password":"Test-Only-Password-123!"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isOk());
    }
}
