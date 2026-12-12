package com.thornes.kapture.service;

import com.thornes.kapture.dto.AdminDto;
import com.thornes.kapture.model.ActivationBug;
import com.thornes.kapture.model.Bug;
import com.thornes.kapture.model.Evenement;
import com.thornes.kapture.model.Joueur;
import com.thornes.kapture.model.Partie;
import com.thornes.kapture.model.SessionJeu;
import com.thornes.kapture.model.Signalement;
import com.thornes.kapture.repository.ActivationBugRepository;
import com.thornes.kapture.repository.BugRepository;
import com.thornes.kapture.repository.EvenementRepository;
import com.thornes.kapture.repository.JoueurRepository;
import com.thornes.kapture.repository.PartieRepository;
import com.thornes.kapture.repository.SessionRepository;
import com.thornes.kapture.repository.SignalementRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class AnalyseService {

    private final JoueurRepository joueurs;
    private final BugRepository bugs;
    private final SessionRepository sessions;
    private final PartieRepository parties;
    private final EvenementRepository evenements;
    private final SignalementRepository signalements;
    private final ActivationBugRepository activations;
    private final ObjectMapper json;

    public AnalyseService(JoueurRepository joueurs, BugRepository bugs, SessionRepository sessions,
                          PartieRepository parties, EvenementRepository evenements,
                          SignalementRepository signalements, ActivationBugRepository activations,
                          ObjectMapper json) {
        this.joueurs = joueurs;
        this.bugs = bugs;
        this.sessions = sessions;
        this.parties = parties;
        this.evenements = evenements;
        this.signalements = signalements;
        this.activations = activations;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public AdminDto.Analysis analyser() {
        Map<String, String> pseudoParJoueur = new HashMap<>();
        for (Joueur joueur : joueurs.findAll()) {
            pseudoParJoueur.put(joueur.getId(), joueur.getPseudonyme());
        }

        List<AnalyseComportementale.SessionVue> sessionsVues = new ArrayList<>();
        for (SessionJeu session : sessions.findAll()) {
            sessionsVues.add(new AnalyseComportementale.SessionVue(session.getId(),
                    pseudoParJoueur.getOrDefault(session.getJoueurId(), session.getJoueurId())));
        }

        List<AnalyseComportementale.BugVu> bugsVus = new ArrayList<>();
        for (Bug bug : bugs.findAll()) {
            bugsVus.add(new AnalyseComportementale.BugVu(bug.getId(), bug.getNom(), bug.isAvantageux()));
        }

        List<AnalyseComportementale.Activation> activationsVues = new ArrayList<>();
        for (ActivationBug activation : activations.findAll()) {
            activationsVues.add(new AnalyseComportementale.Activation(
                    activation.getSessionId(), activation.getBugId(), activation.getActiveLe()));
        }

        Map<String, String> sessionParPartie = new HashMap<>();
        for (Partie partie : parties.findAll()) {
            sessionParPartie.put(partie.getId(), partie.getSessionId());
        }
        List<AnalyseComportementale.Signal> signaux = new ArrayList<>();
        for (Evenement evenement : evenements.findByTypeIn(AnalyseComportementale.TYPES_ANALYSES)) {
            signaux.add(new AnalyseComportementale.Signal(
                    sessionParPartie.get(evenement.getPartieId()),
                    evenement.getType(),
                    evenement.getBugId(),
                    evenement.getHorodatage(),
                    lireRegle(evenement.getEtatJeu())));
        }

        List<AnalyseComportementale.SignalementVu> signalementsVus = new ArrayList<>();
        for (Signalement signalement : signalements.findAll()) {
            signalementsVus.add(new AnalyseComportementale.SignalementVu(signalement.getId(),
                    signalement.getSessionId(), signalement.getBugId(), signalement.getSignaleLe(),
                    signalement.getDescription()));
        }

        AdminDto.Analysis automatique = AnalyseComportementale.analyser(sessionsVues, bugsVus, activationsVues,
                signaux, signalementsVus);

        // Le classement d'un administrateur prime sur le calcul automatique
        List<ClassementManuel.Exposition> expositions = new ArrayList<>();
        for (ActivationBug activation : activations.findAll()) {
            expositions.add(new ClassementManuel.Exposition(activation.getSessionId(), activation.getBugId(),
                    activation.getActiveLe()));
        }
        Map<String, String> adversaireParSession = adversairesParSession(sessions.findAll());
        List<ClassementManuel.Classement> classements = new ArrayList<>();
        for (Signalement signalement : signalements.findAll()) {
            if (signalement.getQualification() != null) {
                classements.add(new ClassementManuel.Classement(signalement.getSessionId(), signalement.getBugId(),
                        signalement.getSignaleLe(), adversaireParSession.get(signalement.getSessionId()),
                        signalement.getQualification(), signalement.getQualifieLe()));
            }
        }
        return ClassementManuel.appliquer(automatique, ClassementManuel.remplacements(classements, expositions));
    }

    /** Pour chaque session d'une partie à deux, la session de l'adversaire. */
    public static Map<String, String> adversairesParSession(List<SessionJeu> toutes) {
        Map<String, List<String>> parPartie = new HashMap<>();
        for (SessionJeu s : toutes) {
            if (s.getMatchId() != null) {
                parPartie.computeIfAbsent(s.getMatchId(), k -> new ArrayList<>()).add(s.getId());
            }
        }
        Map<String, String> resultat = new HashMap<>();
        for (List<String> ids : parPartie.values()) {
            if (ids.size() == 2) {
                resultat.put(ids.get(0), ids.get(1));
                resultat.put(ids.get(1), ids.get(0));
            }
        }
        return resultat;
    }

    private String lireRegle(String donnees) {
        if (Outils.vide(donnees)) {
            return null;
        }
        try {
            Object lu = json.readValue(donnees, Map.class);
            if (lu instanceof Map<?, ?> carte && carte.get("regle") != null) {
                return String.valueOf(carte.get("regle"));
            }
        } catch (RuntimeException e) {
        }
        return null;
    }
}
