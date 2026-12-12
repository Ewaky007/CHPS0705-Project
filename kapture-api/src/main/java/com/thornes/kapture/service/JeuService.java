package com.thornes.kapture.service;

import com.thornes.kapture.dto.SdkDto;
import com.thornes.kapture.model.ActivationBug;
import com.thornes.kapture.model.Bug;
import com.thornes.kapture.model.Evenement;
import com.thornes.kapture.model.Partie;
import com.thornes.kapture.model.SessionJeu;
import com.thornes.kapture.model.Signalement;
import com.thornes.kapture.repository.ActivationBugRepository;
import com.thornes.kapture.repository.BugRepository;
import com.thornes.kapture.repository.EvenementRepository;
import com.thornes.kapture.repository.JeuRepository;
import com.thornes.kapture.repository.JoueurRepository;
import com.thornes.kapture.repository.PartieRepository;
import com.thornes.kapture.repository.SessionRepository;
import com.thornes.kapture.repository.SignalementRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** Opérations appelées par le jeu via le SDK : sessions, événements, signalements, bugs actifs. */
@Service
public class JeuService {

    /** Clé à placer dans les données d'un événement pour le rattacher à un bug (valeur = code du bug). */
    public static final String CLE_BUG = "bug";

    private final JoueurRepository joueurs;
    private final JeuRepository jeux;
    private final BugRepository bugs;
    private final SessionRepository sessions;
    private final PartieRepository parties;
    private final EvenementRepository evenements;
    private final SignalementRepository signalements;
    private final ActivationBugRepository activations;
    private final ObjectMapper json;

    public JeuService(JoueurRepository joueurs, JeuRepository jeux, BugRepository bugs,
                      SessionRepository sessions, PartieRepository parties,
                      EvenementRepository evenements, SignalementRepository signalements,
                      ActivationBugRepository activations, ObjectMapper json) {
        this.joueurs = joueurs;
        this.jeux = jeux;
        this.bugs = bugs;
        this.sessions = sessions;
        this.parties = parties;
        this.evenements = evenements;
        this.signalements = signalements;
        this.activations = activations;
        this.json = json;
    }

    @Transactional
    public SdkDto.SessionCreee demarrerSession(SdkDto.DemarrerSession demande) {
        if (demande == null || Outils.vide(demande.joueurId()) || Outils.vide(demande.jeuId())) {
            throw ApiException.invalide("joueurId et jeuId sont obligatoires");
        }
        if (!joueurs.existsById(demande.joueurId())) {
            throw ApiException.introuvable("Joueur inconnu : " + demande.joueurId());
        }
        if (!jeux.existsById(demande.jeuId())) {
            throw ApiException.introuvable("Jeu inconnu : " + demande.jeuId());
        }
        LocalDateTime maintenant = LocalDateTime.now();
        SessionJeu nouvelle = new SessionJeu(Outils.nouvelId("SES"), demande.joueurId(), demande.jeuId(), maintenant);
        if (!Outils.vide(demande.matchId())) {
            nouvelle.setMatchId(Outils.tronquer(demande.matchId().trim(), 20));
        }
        if ("BLANC".equals(demande.couleur()) || "NOIR".equals(demande.couleur())) {
            nouvelle.setCouleur(demande.couleur());
        }
        SessionJeu session = sessions.save(nouvelle);
        Partie partie = parties.save(new Partie(Outils.nouvelId("PAR"), session.getId(), maintenant));
        return new SdkDto.SessionCreee(session.getId(), partie.getId());
    }

    /** Clôt la session, sa partie en cours et les bugs encore actifs dessus. Sans effet si déjà close. */
    @Transactional
    public void terminerSession(String sessionId, SdkDto.FinSession demande) {
        SessionJeu session = chargerSession(sessionId);
        if (session.getFin() != null) {
            return;
        }
        LocalDateTime maintenant = LocalDateTime.now();
        String resultat = demande == null ? null : Outils.tronquer(demande.resultat(), 10);
        session.setFin(maintenant);
        sessions.save(session);
        for (Partie partie : parties.findBySessionIdOrderByDebutDesc(sessionId)) {
            if (partie.getFin() == null) {
                partie.setFin(maintenant);
                partie.setResultat(resultat);
                parties.save(partie);
            }
        }
        for (ActivationBug activation : activations.findBySessionIdAndDesactiveLeIsNull(sessionId)) {
            activation.setDesactiveLe(maintenant);
            activations.save(activation);
        }
    }

    @Transactional(readOnly = true)
    public List<SdkDto.BugActif> bugsActifs(String sessionId) {
        chargerSession(sessionId);
        List<SdkDto.BugActif> resultat = new ArrayList<>();
        for (ActivationBug activation : activations.findBySessionIdAndDesactiveLeIsNull(sessionId)) {
            bugs.findById(activation.getBugId())
                    .ifPresent(bug -> resultat.add(new SdkDto.BugActif(bug.getId(), bug.getCode(), bug.getNom())));
        }
        return resultat;
    }

    @Transactional
    public SdkDto.LotEnregistre enregistrerEvenements(SdkDto.LotEvenements lot) {
        if (lot == null || Outils.vide(lot.sessionId())) {
            throw ApiException.invalide("sessionId est obligatoire");
        }
        SessionJeu session = chargerSession(lot.sessionId());
        if (lot.events() == null || lot.events().isEmpty()) {
            return new SdkDto.LotEnregistre(0);
        }
        Partie partie = partieCourante(session);
        Map<String, String> bugIdParCode = new HashMap<>();
        for (Bug bug : bugs.findByJeuId(session.getJeuId())) {
            bugIdParCode.put(bug.getCode(), bug.getId());
        }

        List<Evenement> aEnregistrer = new ArrayList<>();
        for (SdkDto.EvenementRecu recu : lot.events()) {
            if (recu == null || Outils.vide(recu.type())) {
                continue;
            }
            String bugId = null;
            if (recu.data() instanceof Map<?, ?> donnees && donnees.get(CLE_BUG) != null) {
                bugId = bugIdParCode.get(String.valueOf(donnees.get(CLE_BUG)));
            }
            aEnregistrer.add(new Evenement(
                    Outils.nouvelIdLong("EVT"),
                    partie.getId(),
                    bugId,
                    Outils.tronquer(recu.type(), 30),
                    Outils.depuisMillis(recu.horodatage()),
                    donneesEnJson(recu.data())));
        }
        evenements.saveAll(aEnregistrer);
        return new SdkDto.LotEnregistre(aEnregistrer.size());
    }

    /**
     */
    @Transactional
    public SdkDto.SignalementCree creerSignalement(SdkDto.NouveauSignalement demande) {
        SdkDto.SignalementRecu recu = demande == null ? null : demande.signalement();
        if (recu == null || Outils.vide(recu.sessionId())) {
            throw ApiException.invalide("signalement.sessionId est obligatoire");
        }
        SessionJeu session = chargerSession(recu.sessionId());
        LocalDateTime date = Outils.depuisMillis(recu.signaleLe());
        LocalDateTime debutFenetre = date.minus(AnalyseComportementale.FENETRE);

        ActivationBug retenue = null;
        for (ActivationBug activation : activations.findBySessionId(session.getId())) {
            boolean activeAvant = !activation.getActiveLe().isAfter(date);
            boolean encoreRecente = activation.getDesactiveLe() == null
                    || !activation.getDesactiveLe().isBefore(debutFenetre);
            if (activeAvant && encoreRecente
                    && (retenue == null || activation.getActiveLe().isAfter(retenue.getActiveLe()))) {
                retenue = activation;
            }
        }
        AnalyseComportementale.Rattachement rattachement = AnalyseComportementale.rattacher(
                retenue == null ? null : retenue.getBugId(),
                signauxRecents(session, debutFenetre, date));
        String bugId = rattachement.bugId();

        String historique = historiqueEnJson(demande.evenementsAvant());

        Signalement signalement = signalements.save(new Signalement(
                Outils.nouvelId("SIG"),
                session.getJoueurId(),
                session.getId(),
                bugId,
                Outils.tronquer(recu.categorie(), 50),
                recu.description(),
                date,
                historique));
        signalement.setClassification(rattachement.classification());
        signalements.save(signalement);
        return new SdkDto.SignalementCree(signalement.getId(), bugId);
    }

    private List<AnalyseComportementale.Signal> signauxRecents(SessionJeu session, LocalDateTime debut,
                                                               LocalDateTime fin) {
        List<String> partieIds = new ArrayList<>();
        for (Partie partie : parties.findBySessionIdOrderByDebutDesc(session.getId())) {
            partieIds.add(partie.getId());
        }
        List<AnalyseComportementale.Signal> signaux = new ArrayList<>();
        if (partieIds.isEmpty()) {
            return signaux;
        }
        for (Evenement evenement : evenements.findByPartieIdInAndTypeInAndHorodatageBetween(
                partieIds, AnalyseComportementale.TYPES_RATTACHEMENT, debut, fin)) {
            signaux.add(new AnalyseComportementale.Signal(session.getId(), evenement.getType(),
                    evenement.getBugId(), evenement.getHorodatage(), null));
        }
        return signaux;
    }

    private String donneesEnJson(Object donnees) {
        if (donnees == null) {
            return null;
        }
        String texte = json.writeValueAsString(donnees);
        return tientDansUneColonneTexte(texte) ? texte : "{\"tronque\":true}";
    }

    /** Sérialise l'historique en ne gardant que les événements les plus récents si le tout est trop long. */
    private String historiqueEnJson(List<SdkDto.EvenementRecu> historique) {
        if (historique == null) {
            return null;
        }
        List<SdkDto.EvenementRecu> restants = historique;
        String texte = json.writeValueAsString(restants);
        while (!tientDansUneColonneTexte(texte) && restants.size() > 1) {
            restants = restants.subList(restants.size() / 2, restants.size());
            texte = json.writeValueAsString(restants);
        }
        return tientDansUneColonneTexte(texte) ? texte : "[]";
    }

    /** Une colonne TEXT de MySQL contient au plus 65 535 octets. */
    private static boolean tientDansUneColonneTexte(String texte) {
        return texte.getBytes(StandardCharsets.UTF_8).length <= 60_000;
    }

    private SessionJeu chargerSession(String sessionId) {
        return sessions.findById(sessionId)
                .orElseThrow(() -> ApiException.introuvable("Session inconnue : " + sessionId));
    }

    /** Partie non terminée la plus récente de la session ; en crée une s'il n'y en a pas. */
    private Partie partieCourante(SessionJeu session) {
        List<Partie> existantes = parties.findBySessionIdOrderByDebutDesc(session.getId());
        for (Partie partie : existantes) {
            if (partie.getFin() == null) {
                return partie;
            }
        }
        if (!existantes.isEmpty()) {
            return existantes.get(0);
        }
        return parties.save(new Partie(Outils.nouvelId("PAR"), session.getId(), LocalDateTime.now()));
    }
}
