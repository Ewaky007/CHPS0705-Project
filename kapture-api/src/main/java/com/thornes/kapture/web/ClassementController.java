package com.thornes.kapture.web;

import com.thornes.kapture.model.Joueur;
import com.thornes.kapture.model.Partie;
import com.thornes.kapture.model.SessionJeu;
import com.thornes.kapture.repository.JoueurRepository;
import com.thornes.kapture.repository.PartieRepository;
import com.thornes.kapture.repository.SessionRepository;
import com.thornes.kapture.service.CalculClassement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Classement des joueurs (onglet Classement de l'espace joueur) : 1 point par victoire,
 * mat ou abandon de l'adversaire ; 0 pour un match nul ou une défaite.
 */
@RestController
public class ClassementController {

    /** Une ligne du classement, telle que l'affiche le site. */
    public record Ligne(int rank, String playerId, String player, int games, int wins, int draws, int losses,
                       int points) {
    }

    private final SessionRepository sessions;
    private final PartieRepository parties;
    private final JoueurRepository joueurs;

    public ClassementController(SessionRepository sessions, PartieRepository parties, JoueurRepository joueurs) {
        this.sessions = sessions;
        this.parties = parties;
        this.joueurs = joueurs;
    }

    @GetMapping("/api/v1/classement")
    @Transactional(readOnly = true)
    public List<Ligne> classement() {
        // Résultat de chaque session : celui de sa partie la plus récente
        Map<String, String> resultatParSession = new HashMap<>();
        Map<String, java.time.LocalDateTime> debutPartie = new HashMap<>();
        for (Partie partie : parties.findAll()) {
            java.time.LocalDateTime connu = debutPartie.get(partie.getSessionId());
            if (connu == null || partie.getDebut().isAfter(connu)) {
                debutPartie.put(partie.getSessionId(), partie.getDebut());
                resultatParSession.put(partie.getSessionId(), partie.getResultat());
            }
        }
        List<CalculClassement.Participation> participations = new ArrayList<>();
        for (SessionJeu session : sessions.findAll()) {
            if (session.getMatchId() != null) {
                participations.add(new CalculClassement.Participation(session.getMatchId(), session.getJoueurId(),
                        session.getFin() == null ? null : resultatParSession.get(session.getId()), session.getFin()));
            }
        }
        Map<String, String> pseudos = new HashMap<>();
        for (Joueur joueur : joueurs.findAll()) {
            pseudos.put(joueur.getId(), joueur.getPseudonyme());
        }
        List<Ligne> lignes = new ArrayList<>();
        for (CalculClassement.Ligne l : CalculClassement.calculer(participations)) {
            lignes.add(new Ligne(l.rang(), l.joueurId(), pseudos.getOrDefault(l.joueurId(), l.joueurId()),
                    l.parties(), l.victoires(), l.nuls(), l.defaites(), l.points()));
        }
        return lignes;
    }
}
