package com.thornes.kapture.service;

import com.thornes.kapture.repository.UtilisateurRepository;
import java.util.Locale;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

public class UtilisateurDetailsService implements UserDetailsService {

    private final UtilisateurRepository utilisateurs;

    public UtilisateurDetailsService(UtilisateurRepository utilisateurs) {
        this.utilisateurs = utilisateurs;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String identifiant = username.trim();
        var utilisateur = utilisateurs.findById(identifiant)
                .or(() -> utilisateurs.findById(identifiant.toLowerCase(Locale.ROOT)))
                .orElseThrow(() -> new UsernameNotFoundException("Compte introuvable"));
        return User.withUsername(utilisateur.getUsername())
                .password(utilisateur.getPasswordHash())
                .roles(utilisateur.getRole().name())
                .build();
    }
}
