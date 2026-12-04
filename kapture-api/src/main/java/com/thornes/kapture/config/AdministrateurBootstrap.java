package com.thornes.kapture.config;

import com.thornes.kapture.model.RoleUtilisateur;
import com.thornes.kapture.model.Utilisateur;
import com.thornes.kapture.repository.UtilisateurRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdministrateurBootstrap implements ApplicationRunner {

    private final UtilisateurRepository utilisateurs;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public AdministrateurBootstrap(UtilisateurRepository utilisateurs, PasswordEncoder passwordEncoder,
                                   @Value("${kapture.admin.username:}") String username,
                                   @Value("${kapture.admin.password:}") String password) {
        this.utilisateurs = utilisateurs;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank() && password.isBlank()) {
            return;
        }
        if (username.isBlank() || password.isBlank()) {
            throw new IllegalStateException("KAPTURE_ADMIN_USERNAME et KAPTURE_ADMIN_PASSWORD doivent être définis ensemble.");
        }
        if (username.trim().length() > 100) {
            throw new IllegalStateException("KAPTURE_ADMIN_USERNAME ne peut pas dépasser 100 caractères.");
        }
        if (password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("KAPTURE_ADMIN_PASSWORD doit contenir entre 12 et 72 octets UTF-8.");
        }
        String identifiant = username.trim().toLowerCase(Locale.ROOT);
        if (utilisateurs.countByRole(RoleUtilisateur.ADMIN) == 0) {
            utilisateurs.save(new Utilisateur(identifiant, passwordEncoder.encode(password),
                    RoleUtilisateur.ADMIN, null));
        }
    }
}
