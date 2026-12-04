package com.thornes.kapture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.thornes.kapture.repository.UtilisateurRepository;
import com.thornes.kapture.repository.JoueurRepository;
import com.thornes.kapture.model.RoleUtilisateur;
import jakarta.servlet.http.Cookie;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class PlayerAuthenticationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UtilisateurRepository utilisateurs;

    @Autowired
    private JoueurRepository joueurs;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void playerCanCreatePasswordOnceAndCannotAccessAdminRoutes() throws Exception {
        var csrf = csrf();
        var registration = mockMvc.perform(post("/api/v1/auth/player/register")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json")
                        .content("""
                                {"playerId":"JOU-001","email":"joueur001@example.com","password":"Player-Only-Password-123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("JOU-001"))
                .andExpect(jsonPath("$.role").value("PLAYER"))
                .andExpect(jsonPath("$.playerLinked").value(true))
                .andReturn();

        var account = utilisateurs.findById("JOU-001").orElseThrow();
        assertThat(account.getRole()).isEqualTo(RoleUtilisateur.USER);
        assertThat(account.getPlayerId()).isEqualTo("JOU-001");
        assertThat(account.getPasswordHash()).isNotEqualTo("Player-Only-Password-123");
        MockHttpSession session = (MockHttpSession) registration.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("PLAYER"))
                .andExpect(jsonPath("$.playerLinked").value(true));
        mockMvc.perform(get("/api/v1/admin/scenarios").session(session))
                .andExpect(status().isForbidden());

        var nextCsrf = csrf(session);
        mockMvc.perform(post("/api/v1/auth/player/register")
                        .session(session)
                        .cookie(nextCsrf.cookie())
                        .header("X-XSRF-TOKEN", nextCsrf.token())
                        .contentType("application/json")
                        .content("""
                                {"playerId":"JOU-001","email":"joueur001@example.com","password":"Player-Only-Password-123"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void playerCannotSetPasswordWithAnotherPlayersEmail() throws Exception {
        var csrf = csrf();
        mockMvc.perform(post("/api/v1/auth/player/register")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json")
                        .content("""
                                {"playerId":"JOU-001","email":"wrong@example.com","password":"Player-Only-Password-123"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userRegistrationCreatesAndLinksAPlayerProfile() throws Exception {
        String username = "free-user-" + UUID.randomUUID();
        String password = "User-Only-Password-123!";
        String body = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
        var csrf = csrf();

        var registration = mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.role").value("PLAYER"))
                .andExpect(jsonPath("$.playerLinked").value(true))
                .andExpect(jsonPath("$.playerId").isNotEmpty())
                .andReturn();

        var account = utilisateurs.findById(username).orElseThrow();
        assertThat(account.getRole()).isEqualTo(RoleUtilisateur.USER);
        assertThat(account.getPlayerId()).isNotNull();
        assertThat(account.getPasswordHash()).isNotEqualTo(password);
        var player = joueurs.findById(account.getPlayerId()).orElseThrow();
        assertThat(player.getPseudonyme()).isEqualTo(username);
        assertThat(player.getEmail()).isNull();
        assertThat(player.getIban()).isNull();
        mockMvc.perform(post("/api/v1/sessions")
                        .contentType("application/json")
                        .content("{\"joueurId\":\"" + account.getPlayerId() + "\",\"jeuId\":\"ECHECS\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sessionId").isNotEmpty());

        MockHttpSession session = (MockHttpSession) registration.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerLinked").value(true))
                .andExpect(jsonPath("$.playerId").value(account.getPlayerId()));
        mockMvc.perform(get("/api/v1/admin/scenarios").session(session))
                .andExpect(status().isForbidden());

        var nextCsrf = csrf(session);
        mockMvc.perform(post("/api/v1/auth/register")
                        .session(session)
                        .cookie(nextCsrf.cookie())
                        .header("X-XSRF-TOKEN", nextCsrf.token())
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void existingUnlinkedUserGetsPlayerProfileOnLogin() throws Exception {
        String username = "legacy-user-" + UUID.randomUUID();
        String password = "Legacy-User-Password-123!";
        utilisateurs.save(new com.thornes.kapture.model.Utilisateur(
                username, passwordEncoder.encode(password), (String) null));
        var csrf = csrf();

        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json")
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerLinked").value(true))
                .andExpect(jsonPath("$.playerId").isNotEmpty());

        var account = utilisateurs.findById(username).orElseThrow();
        assertThat(account.getPlayerId()).isNotNull();
        assertThat(joueurs.existsById(account.getPlayerId())).isTrue();
    }

    private Csrf csrf() throws Exception {
        return csrf(null);
    }

    private Csrf csrf(MockHttpSession session) throws Exception {
        var request = get("/api/v1/auth/csrf");
        if (session != null) {
            request.session(session);
        }
        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn();
        Matcher matcher = Pattern.compile("\"token\":\"([^\"]+)\"")
                .matcher(result.getResponse().getContentAsString());
        assertThat(matcher.find()).isTrue();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        return new Csrf(cookie, matcher.group(1));
    }

    private record Csrf(Cookie cookie, String token) {
    }
}
