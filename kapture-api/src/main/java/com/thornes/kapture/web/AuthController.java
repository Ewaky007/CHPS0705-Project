package com.thornes.kapture.web;

import com.thornes.kapture.dto.AuthDto;
import com.thornes.kapture.model.RoleUtilisateur;
import com.thornes.kapture.model.Joueur;
import com.thornes.kapture.model.Utilisateur;
import com.thornes.kapture.repository.JoueurRepository;
import com.thornes.kapture.repository.UtilisateurRepository;
import com.thornes.kapture.service.PlayerProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final UtilisateurRepository utilisateurs;
    private final JoueurRepository joueurs;
    private final PasswordEncoder passwordEncoder;
    private final CookieCsrfTokenRepository csrfTokenRepository;
    private final PlayerProfileService profilsJoueur;

    public AuthController(AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContextRepository,
                          UtilisateurRepository utilisateurs,
                          JoueurRepository joueurs,
                          PasswordEncoder passwordEncoder,
                          CookieCsrfTokenRepository csrfTokenRepository,
                          PlayerProfileService profilsJoueur) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.utilisateurs = utilisateurs;
        this.joueurs = joueurs;
        this.passwordEncoder = passwordEncoder;
        this.csrfTokenRepository = csrfTokenRepository;
        this.profilsJoueur = profilsJoueur;
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken csrfToken) {
        return Map.of("token", csrfToken.getToken());
    }

    @GetMapping("/status")
    public AuthDto.Etat status() {
        return new AuthDto.Etat(utilisateurs.countByRole(RoleUtilisateur.ADMIN) > 0);
    }

    @GetMapping("/me")
    public AuthDto.Utilisateur me(Authentication authentication) {
        return utilisateur(authentication);
    }

    @PostMapping("/login")
    public AuthDto.Utilisateur login(@Valid @RequestBody AuthDto.Connexion connexion,
                                     HttpServletRequest request, HttpServletResponse response) {
        return authentifier(connexion.username(), connexion.password(), request, response);
    }

    @PostMapping("/register")
    public AuthDto.Utilisateur registerUser(@Valid @RequestBody AuthDto.CreationUtilisateur creation,
                                            HttpServletRequest request, HttpServletResponse response) {
        if (creation.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le mot de passe ne peut pas dépasser 72 octets UTF-8.");
        }

        String username = creation.username().trim().toLowerCase(Locale.ROOT);
        if (utilisateurs.existsById(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un compte existe déjà pour cet identifiant.");
        }

        utilisateurs.save(new Utilisateur(username, passwordEncoder.encode(creation.password()), (String) null));
        return authentifier(username, creation.password(), request, response);
    }

    @PostMapping("/player/register")
    public AuthDto.Utilisateur registerPlayer(@Valid @RequestBody AuthDto.CreationJoueur creation,
                                              HttpServletRequest request, HttpServletResponse response) {
        if (creation.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le mot de passe ne peut pas dépasser 72 octets UTF-8.");
        }

        Joueur joueur = joueurs.findById(creation.playerId().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Identifiant joueur ou adresse e-mail incorrect."));
        if (joueur.getEmail() == null || !joueur.getEmail().equalsIgnoreCase(creation.email().trim())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Identifiant joueur ou adresse e-mail incorrect.");
        }
        if (utilisateurs.existsById(joueur.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un accès existe déjà pour ce joueur.");
        }

        utilisateurs.save(new Utilisateur(joueur.getId(), passwordEncoder.encode(creation.password()),
                joueur.getId()));
        return authentifier(joueur.getId(), creation.password(), request, response);
    }

    private AuthDto.Utilisateur authentifier(String username, String password,
                                             HttpServletRequest request, HttpServletResponse response) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiant ou mot de passe incorrect.");
        }
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            username.trim(), password));
        } catch (AuthenticationException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiant ou mot de passe incorrect.");
        }

        request.getSession(true);
        request.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        csrfTokenRepository.saveToken(null, request, response);
        return utilisateur(authentication);
    }

    private AuthDto.Utilisateur utilisateur(Authentication authentication) {
        String role = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")) ? "ADMIN" : "PLAYER";
        String username = authentication.getName();
        String playerId = role.equals("ADMIN") ? null
                : profilsJoueur.ensurePlayerProfile(username);
        return new AuthDto.Utilisateur(username, role, playerId != null, playerId);
    }

    @PostMapping("/logout")
    public void logout(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler().logout(request, response, authentication);
        csrfTokenRepository.saveToken(null, request, response);
    }
}
