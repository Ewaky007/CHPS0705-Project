package com.thornes.kapture.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Sécurité du Proof of Concept : toutes les routes sont ouvertes, sans authentification.
 * À remplacer par une vraie authentification (ex. jetons JWT, déjà dans les dépendances)
 * avant toute mise en ligne : les routes /api/v1/admin/** ne doivent pas rester publiques.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // API REST sans session ni formulaire : pas de jeton CSRF à vérifier
                .csrf(csrf -> csrf.disable())
                // nécessaire pour afficher la console H2 (profil "h2"), qui utilise des frames
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .authorizeHttpRequests(autorisations -> autorisations.anyRequest().permitAll());
        return http.build();
    }
}
