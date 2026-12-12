package com.thornes.kapture.service;

import com.thornes.kapture.model.Joueur;
import com.thornes.kapture.model.RoleUtilisateur;
import com.thornes.kapture.model.Utilisateur;
import com.thornes.kapture.repository.JoueurRepository;
import com.thornes.kapture.repository.UtilisateurRepository;
import java.util.Locale;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlayerProfileService implements CommandLineRunner {

    private final UtilisateurRepository utilisateurs;
    private final JoueurRepository joueurs;

    public PlayerProfileService(UtilisateurRepository utilisateurs, JoueurRepository joueurs) {
        this.utilisateurs = utilisateurs;
        this.joueurs = joueurs;
    }

    @Transactional
    public String ensurePlayerProfile(String username) {
        var utilisateur = utilisateurs.findById(username)
                .or(() -> utilisateurs.findById(username.toLowerCase(Locale.ROOT)))
                .orElseThrow();
        return linkPlayerIfNeeded(utilisateur);
    }

    @Override
    @Transactional
    public void run(String... args) {
        utilisateurs.findAllByRoleAndPlayerIdIsNull(RoleUtilisateur.USER)
                .forEach(this::linkPlayerIfNeeded);
    }

    private String linkPlayerIfNeeded(Utilisateur utilisateur) {
        if (utilisateur.getRole() != RoleUtilisateur.USER) {
            return null;
        }
        if (utilisateur.getPlayerId() != null) {
            return utilisateur.getPlayerId();
        }

        String playerId;
        do {
            playerId = Outils.nouvelId("JOU");
        } while (joueurs.existsById(playerId));

        joueurs.save(new Joueur(playerId, Outils.tronquer(utilisateur.getUsername(), 50)));
        utilisateur.linkToPlayer(playerId);
        utilisateurs.save(utilisateur);
        return playerId;
    }
}
