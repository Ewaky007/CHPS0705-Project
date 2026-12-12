package com.thornes.kapture.service;

import com.thornes.kapture.dto.AdminDto;
import com.thornes.kapture.model.ActivationBug;
import com.thornes.kapture.model.Bug;
import com.thornes.kapture.model.Jeu;
import com.thornes.kapture.model.Joueur;
import com.thornes.kapture.model.SessionJeu;
import com.thornes.kapture.model.Signalement;
import com.thornes.kapture.repository.ActivationBugRepository;
import com.thornes.kapture.repository.BugRepository;
import com.thornes.kapture.repository.EvenementRepository;
import com.thornes.kapture.repository.JeuRepository;
import com.thornes.kapture.repository.JoueurRepository;
import com.thornes.kapture.repository.PartieRepository;
import com.thornes.kapture.model.Evenement;
import com.thornes.kapture.model.Partie;
import com.thornes.kapture.repository.SessionRepository;
import com.thornes.kapture.repository.SignalementRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** Opérations de l'interface d'administration : consultation et pilotage des bugs expérimentaux. */
@Service
public class AdminService {

    private static final int TAILLE_MAX_JOURNAL = 200;

    /** Statuts de traitement d'un signalement. */
    public static final Set<String> STATUTS = Set.of(
            Signalement.STATUT_A_QUALIFIER, Signalement.STATUT_EN_ANALYSE, Signalement.STATUT_QUALIFIE);
    /** Qualifications d'un signalement : les 6 comportements de l'analyse comportementale. */
    public static final Set<String> QUALIFICATIONS = Set.of(
            AnalyseComportementale.DECLARATION_IMMEDIATE, AnalyseComportementale.EXPLOITATION_SIGNALEE,
            AnalyseComportementale.OBSERVATION_SILENCIEUSE, AnalyseComportementale.EXPLOITATION_VOLONTAIRE,
            AnalyseComportementale.UTILISATION_NON_IDENTIFIEE, AnalyseComportementale.EXPOSITION_SANS_REACTION);

    private final JoueurRepository joueurs;
    private final JeuRepository jeux;
    private final BugRepository bugs;
    private final SessionRepository sessions;
    private final EvenementRepository evenements;
    private final SignalementRepository signalements;
    private final ActivationBugRepository activations;
    private final PartieRepository parties;
    private final ObjectMapper json;

    public AdminService(JoueurRepository joueurs, JeuRepository jeux, BugRepository bugs,
                        SessionRepository sessions, EvenementRepository evenements,
                        SignalementRepository signalements, ActivationBugRepository activations,
                        PartieRepository parties, ObjectMapper json) {
        this.parties = parties;
        this.joueurs = joueurs;
        this.jeux = jeux;
        this.bugs = bugs;
        this.sessions = sessions;
        this.evenements = evenements;
        this.signalements = signalements;
        this.activations = activations;
        this.json = json;
    }

    // ------------------------------------------------------------------ consultation

    @Transactional(readOnly = true)
    public List<AdminDto.Scenario> scenarios() {
        List<ActivationBug> toutesActivations = activations.findAll();
        List<Signalement> tousSignalements = signalements.findAll();
        List<AdminDto.Scenario> resultat = new ArrayList<>();

        List<Bug> tousBugs = new ArrayList<>(bugs.findAll());
        tousBugs.sort(Comparator.comparing(Bug::getId));
        for (Bug bug : tousBugs) {
            int nbActivations = 0;
            Set<String> sessionsConcernees = new LinkedHashSet<>();
            List<String> sessionsActives = new ArrayList<>();
            for (ActivationBug activation : toutesActivations) {
                if (!activation.getBugId().equals(bug.getId())) {
                    continue;
                }
                nbActivations++;
                sessionsConcernees.add(activation.getSessionId());
                if (activation.estActive()) {
                    sessionsActives.add(activation.getSessionId());
                }
            }
            int nbSignalements = 0;
            for (Signalement signalement : tousSignalements) {
                if (bug.getId().equals(signalement.getBugId())) {
                    nbSignalements++;
                }
            }
            resultat.add(new AdminDto.Scenario(
                    bug.getId(), bug.getCode(), bug.getNom(), bug.getDescription(), bug.getType(),
                    bug.getGravite(), bug.isAvantageux(), !sessionsActives.isEmpty(), nbActivations,
                    sessionsConcernees.size(), nbSignalements, sessionsActives));
        }
        return resultat;
    }

    @Transactional(readOnly = true)
    public List<AdminDto.Session> sessions() {
        Map<String, String> pseudoParJoueur = pseudosParJoueur();
        Map<String, String> nomParJeu = new HashMap<>();
        for (Jeu jeu : jeux.findAll()) {
            nomParJeu.put(jeu.getId(), jeu.getNom());
        }
        Map<String, String> nomParBug = nomsParBug();

        Map<String, Long> evenementsParSession = new HashMap<>();
        for (Object[] ligne : evenements.compterParSession()) {
            evenementsParSession.put((String) ligne[0], ((Number) ligne[1]).longValue());
        }
        Map<String, Set<String>> scenariosParSession = new HashMap<>();
        for (ActivationBug activation : activations.findAll()) {
            String nom = nomParBug.getOrDefault(activation.getBugId(), activation.getBugId());
            scenariosParSession.computeIfAbsent(activation.getSessionId(), cle -> new LinkedHashSet<>()).add(nom);
        }
        Map<String, Integer> signalementsParSession = new HashMap<>();
        for (Signalement signalement : signalements.findAll()) {
            signalementsParSession.merge(signalement.getSessionId(), 1, Integer::sum);
        }

        List<AdminDto.Session> resultat = new ArrayList<>();
        for (SessionJeu session : sessions.findAllByOrderByDebutDesc()) {
            resultat.add(new AdminDto.Session(
                    session.getId(),
                    pseudoParJoueur.getOrDefault(session.getJoueurId(), session.getJoueurId()),
                    nomParJeu.getOrDefault(session.getJeuId(), session.getJeuId()),
                    Outils.versMillis(session.getDebut()),
                    Outils.versMillisOuNull(session.getFin()),
                    session.getFin() == null ? "EN_COURS" : "TERMINEE",
                    new ArrayList<>(scenariosParSession.getOrDefault(session.getId(), Set.of())),
                    evenementsParSession.getOrDefault(session.getId(), 0L),
                    signalementsParSession.getOrDefault(session.getId(), 0)));
        }
        return resultat;
    }

    @Transactional(readOnly = true)
    public List<AdminDto.Report> signalements() {
        Map<String, String> pseudoParJoueur = pseudosParJoueur();
        Map<String, String> nomParBug = nomsParBug();
        List<ActivationBug> toutesActivations = activations.findAll();

        List<SessionJeu> toutesSessions = sessions.findAll();

        List<AdminDto.Report> resultat = new ArrayList<>();
        for (Signalement signalement : signalements.findAllByOrderBySignaleLeDesc()) {
            resultat.add(versReport(signalement, pseudoParJoueur, nomParBug, toutesActivations, toutesSessions));
        }
        return resultat;
    }

    /** Supprime définitivement un signalement (les sessions et événements de la partie sont conservés). */
    @Transactional
    public void supprimerSignalement(String id) {
        Signalement signalement = signalements.findById(id)
                .orElseThrow(() -> ApiException.introuvable("Signalement inconnu : " + id));
        signalements.delete(signalement);
    }

    /**
     * Classe un signalement : statut de traitement, qualification et note de l'administrateur.
     * L'action apparaît dans le journal d'activité.
     */
    @Transactional
    public AdminDto.Report qualifier(String id, AdminDto.Qualification demande, String administrateur) {
        Signalement signalement = signalements.findById(id)
                .orElseThrow(() -> ApiException.introuvable("Signalement inconnu : " + id));
        if (demande == null || !STATUTS.contains(demande.status())) {
            throw ApiException.invalide("Statut inconnu : choisir parmi " + STATUTS);
        }
        String qualification = Outils.vide(demande.qualification()) ? null : demande.qualification();
        if (qualification != null && !QUALIFICATIONS.contains(qualification)) {
            throw ApiException.invalide("Qualification inconnue : choisir parmi " + QUALIFICATIONS);
        }
        if (Signalement.STATUT_QUALIFIE.equals(demande.status()) && qualification == null) {
            throw ApiException.invalide("Choisissez une qualification avant de marquer le signalement « Qualifié ».");
        }
        String note = Outils.vide(demande.note()) ? null : Outils.tronquer(demande.note().trim(), 2000);
        signalement.qualifier(demande.status(), qualification, note,
                Outils.tronquer(administrateur, 100), LocalDateTime.now());
        signalements.save(signalement);
        return versReport(signalement, pseudosParJoueur(), nomsParBug(), activations.findAll(), sessions.findAll());
    }

    /** Un signalement avec l'historique des événements envoyé par le jeu (coups, état du plateau...). */
    @Transactional(readOnly = true)
    public AdminDto.ReportDetail signalement(String id) {
        Signalement signalement = signalements.findById(id)
                .orElseThrow(() -> ApiException.introuvable("Signalement inconnu : " + id));
        Map<String, String> pseudoParJoueur = pseudosParJoueur();
        List<SessionJeu> toutesSessions = sessions.findAll();
        AdminDto.Report resume = versReport(signalement, pseudoParJoueur, nomsParBug(), activations.findAll(),
                toutesSessions);

        // Les joueurs de la partie : celui qui signale et, en partie à deux, son adversaire
        SessionJeu sessionSignaleur = sessions.findById(signalement.getSessionId()).orElse(null);
        List<SessionJeu> sessionsPartie = new ArrayList<>();
        if (sessionSignaleur != null) {
            sessionsPartie.add(sessionSignaleur);
            SessionJeu adversaire = adversaire(sessionSignaleur, toutesSessions);
            if (adversaire != null) {
                sessionsPartie.add(adversaire);
            }
        }
        List<RapportPartie.Participant> participants = new ArrayList<>();
        List<AdminDto.Participant> joueursPartie = new ArrayList<>();
        for (SessionJeu s : sessionsPartie) {
            String pseudo = pseudoParJoueur.getOrDefault(s.getJoueurId(), s.getJoueurId());
            participants.add(new RapportPartie.Participant(s.getId(), pseudo, s.getCouleur()));
            joueursPartie.add(new AdminDto.Participant(s.getId(), pseudo, s.getCouleur(),
                    s.getId().equals(signalement.getSessionId())));
        }

        RapportPartie.Resultat partie = RapportPartie.analyser(signalement.getSessionId(), participants,
                faitsDesSessions(sessionsPartie), signalement.getSignaleLe());

        List<AdminDto.Move> coups = new ArrayList<>();
        for (RapportPartie.Coup c : partie.coups()) {
            coups.add(new AdminDto.Move(c.numero(), Outils.versMillis(c.quand()), c.joueur(), c.couleur(),
                    c.piece(), c.de(), c.vers(), c.supplementaire(), c.apresSignalement()));
        }
        List<AdminDto.GameEvent> evenementsPartie = new ArrayList<>();
        for (RapportPartie.EvenementJoueur e : partie.evenements()) {
            evenementsPartie.add(new AdminDto.GameEvent(Outils.versMillis(e.quand()), e.joueur(), e.couleur(),
                    e.type(), e.donnees()));
        }
        List<AdminDto.Exploit> exploits = new ArrayList<>();
        for (RapportPartie.Exploitation e : partie.exploitations()) {
            exploits.add(new AdminDto.Exploit(e.joueur(), e.fois(), new ArrayList<>(e.bugs())));
        }
        // Exposition de l'analyse comportementale que le classement de ce signalement remplacera
        List<ClassementManuel.Exposition> expositions = new ArrayList<>();
        for (ActivationBug activation : activations.findAll()) {
            expositions.add(new ClassementManuel.Exposition(activation.getSessionId(), activation.getBugId(),
                    activation.getActiveLe()));
        }
        SessionJeu adversaire = sessionsPartie.size() > 1 ? sessionsPartie.get(1) : null;
        ClassementManuel.Cible cible = ClassementManuel.cible(signalement.getSessionId(), signalement.getBugId(),
                signalement.getSignaleLe(), adversaire == null ? null : adversaire.getId(), expositions);
        AdminDto.AnalysisTarget cibleAnalyse = null;
        if (cible != null) {
            String joueurCible = cible.sessionId();
            for (SessionJeu s : toutesSessions) {
                if (s.getId().equals(cible.sessionId())) {
                    joueurCible = pseudoParJoueur.getOrDefault(s.getJoueurId(), s.getJoueurId());
                }
            }
            cibleAnalyse = new AdminDto.AnalysisTarget(cible.sessionId(), joueurCible, cible.bugId(),
                    nomsParBug().getOrDefault(cible.bugId(), cible.bugId()));
        }
        return new AdminDto.ReportDetail(resume, lireHistorique(signalement.getEvenementsAvant()), joueursPartie,
                coups, evenementsPartie, new AdminDto.Verdict(partie.verdict(), partie.explication(), exploits),
                cibleAnalyse);
    }

    /** L'autre session de la même partie à deux joueurs (null en partie solo). */
    private static SessionJeu adversaire(SessionJeu session, List<SessionJeu> toutesSessions) {
        if (session == null || session.getMatchId() == null) {
            return null;
        }
        for (SessionJeu autre : toutesSessions) {
            if (session.getMatchId().equals(autre.getMatchId()) && !autre.getId().equals(session.getId())) {
                return autre;
            }
        }
        return null;
    }

    /** Coups et événements liés aux bugs des sessions données, avec leurs données JSON relues. */
    private List<RapportPartie.Fait> faitsDesSessions(List<SessionJeu> sessionsPartie) {
        Map<String, String> sessionParPartie = new HashMap<>();
        for (SessionJeu s : sessionsPartie) {
            for (Partie p : parties.findBySessionIdOrderByDebutDesc(s.getId())) {
                sessionParPartie.put(p.getId(), s.getId());
            }
        }
        List<RapportPartie.Fait> faits = new ArrayList<>();
        if (sessionParPartie.isEmpty()) {
            return faits;
        }
        Set<String> types = new LinkedHashSet<>(RapportPartie.TYPES_A_MONTRER);
        types.add(RapportPartie.COUP);
        for (Evenement e : evenements.findByPartieIdInAndTypeIn(sessionParPartie.keySet(), types)) {
            faits.add(new RapportPartie.Fait(sessionParPartie.get(e.getPartieId()), e.getType(),
                    e.getHorodatage(), lireObjet(e.getEtatJeu())));
        }
        return faits;
    }

    private Map<?, ?> lireObjet(String texte) {
        if (Outils.vide(texte)) {
            return null;
        }
        try {
            return json.readValue(texte, Map.class);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private AdminDto.Report versReport(Signalement signalement, Map<String, String> pseudoParJoueur,
                                       Map<String, String> nomParBug, List<ActivationBug> toutesActivations,
                                       List<SessionJeu> toutesSessions) {
        SessionJeu session = null;
        for (SessionJeu s : toutesSessions) {
            if (s.getId().equals(signalement.getSessionId())) {
                session = s;
                break;
            }
        }
        SessionJeu autre = adversaire(session, toutesSessions);
        return new AdminDto.Report(
                signalement.getId(),
                signalement.getSessionId(),
                pseudoParJoueur.getOrDefault(signalement.getJoueurId(), signalement.getJoueurId()),
                signalement.getBugId() == null ? null : nomParBug.get(signalement.getBugId()),
                signalement.getCategorie(),
                signalement.getDescription(),
                signalement.getStatut(),
                Outils.versMillis(signalement.getSignaleLe()),
                delaiAvantSignalement(signalement, toutesActivations),
                session == null ? null : session.getCouleur(),
                autre == null ? null : pseudoParJoueur.getOrDefault(autre.getJoueurId(), autre.getJoueurId()),
                signalement.getClassification(),
                signalement.getQualification(),
                signalement.getNoteAdmin(),
                signalement.getQualifiePar(),
                Outils.versMillisOuNull(signalement.getQualifieLe()));
    }

    /** Relit la colonne evenements_avant (JSON) ; renvoie une liste vide si elle est absente ou illisible. */
    private List<AdminDto.ReportEvent> lireHistorique(String texte) {
        List<AdminDto.ReportEvent> resultat = new ArrayList<>();
        if (Outils.vide(texte)) {
            return resultat;
        }
        List<?> lus;
        try {
            lus = json.readValue(texte, List.class);
        } catch (RuntimeException e) {
            return resultat;
        }
        for (Object element : lus) {
            if (element instanceof Map<?, ?> evenement && evenement.get("type") != null) {
                Object horodatage = evenement.get("horodatage");
                resultat.add(new AdminDto.ReportEvent(
                        String.valueOf(evenement.get("type")),
                        horodatage instanceof Number nombre ? nombre.longValue() : null,
                        evenement.get("data")));
            }
        }
        return resultat;
    }

    /** Journal horodaté : commandes administrateur, signalements reçus, débuts et fins de session. */
    @Transactional(readOnly = true)
    public List<AdminDto.Activity> journal() {
        Map<String, String> pseudoParJoueur = pseudosParJoueur();
        Map<String, String> nomParBug = nomsParBug();
        List<AdminDto.Activity> entrees = new ArrayList<>();

        for (ActivationBug activation : activations.findAll()) {
            String detail = nomParBug.getOrDefault(activation.getBugId(), activation.getBugId())
                    + " · " + activation.getSessionId();
            entrees.add(new AdminDto.Activity(Outils.versMillis(activation.getActiveLe()),
                    "Scénario activé", detail, "blue", activation.getAdmin()));
            if (activation.getDesactiveLe() != null) {
                entrees.add(new AdminDto.Activity(Outils.versMillis(activation.getDesactiveLe()),
                        "Scénario désactivé", detail, "purple", activation.getAdmin()));
            }
        }
        for (Signalement signalement : signalements.findAll()) {
            entrees.add(new AdminDto.Activity(Outils.versMillis(signalement.getSignaleLe()),
                    "Signalement reçu",
                    signalement.getId() + " · " + Outils.tronquer(texteOuVide(signalement.getDescription()), 60),
                    "orange", null));
            if (signalement.getQualifieLe() != null) {
                entrees.add(new AdminDto.Activity(Outils.versMillis(signalement.getQualifieLe()),
                        "Signalement classé",
                        signalement.getId() + " · " + signalement.getStatut()
                                + (signalement.getQualification() == null ? "" : " · " + signalement.getQualification()),
                        "green", signalement.getQualifiePar()));
            }
        }
        for (SessionJeu session : sessions.findAll()) {
            String detail = session.getId() + " · "
                    + pseudoParJoueur.getOrDefault(session.getJoueurId(), session.getJoueurId());
            entrees.add(new AdminDto.Activity(Outils.versMillis(session.getDebut()),
                    "Session démarrée", detail, "blue", null));
            if (session.getFin() != null) {
                entrees.add(new AdminDto.Activity(Outils.versMillis(session.getFin()),
                        "Session terminée", detail, "green", null));
            }
        }
        entrees.sort(Comparator.comparingLong(AdminDto.Activity::timestamp).reversed());
        return entrees.size() > TAILLE_MAX_JOURNAL ? entrees.subList(0, TAILLE_MAX_JOURNAL) : entrees;
    }

    // ------------------------------------------------------------------ pilotage

    /** Active un bug sur une session en cours. Sans effet s'il y est déjà actif. */
    @Transactional
    public void activer(String bugId, AdminDto.CommandeScenario commande, String nomAdministrateur) {
        Bug bug = chargerBug(bugId);
        SessionJeu session = chargerSession(commande);
        if (session.getFin() != null) {
            throw ApiException.conflit("La session " + session.getId() + " est terminée");
        }
        if (!bug.getJeuId().equals(session.getJeuId())) {
            throw ApiException.invalide("Ce scénario ne concerne pas le jeu de cette session");
        }
        if (activationEnCours(bugId, session.getId()) != null) {
            return;
        }
        activations.save(new ActivationBug(Outils.nouvelId("ACT"), bugId, session.getId(),
                Outils.tronquer(nomAdministrateur, 100), LocalDateTime.now()));
    }

    @Transactional
    public void desactiver(String bugId, AdminDto.CommandeScenario commande) {
        chargerBug(bugId);
        SessionJeu session = chargerSession(commande);
        ActivationBug activation = activationEnCours(bugId, session.getId());
        if (activation == null) {
            throw ApiException.conflit("Ce scénario n'est pas actif sur la session " + session.getId());
        }
        activation.setDesactiveLe(LocalDateTime.now());
        activations.save(activation);
    }

    // ------------------------------------------------------------------ outils internes

    private Bug chargerBug(String bugId) {
        return bugs.findById(bugId).orElseThrow(() -> ApiException.introuvable("Scénario inconnu : " + bugId));
    }

    private SessionJeu chargerSession(AdminDto.CommandeScenario commande) {
        if (commande == null || Outils.vide(commande.sessionId())) {
            throw ApiException.invalide("sessionId est obligatoire");
        }
        return sessions.findById(commande.sessionId())
                .orElseThrow(() -> ApiException.introuvable("Session inconnue : " + commande.sessionId()));
    }

    private ActivationBug activationEnCours(String bugId, String sessionId) {
        for (ActivationBug activation : activations.findBySessionIdAndDesactiveLeIsNull(sessionId)) {
            if (activation.getBugId().equals(bugId)) {
                return activation;
            }
        }
        return null;
    }

    /** Secondes écoulées entre l'activation du bug sur la session et le signalement (null si non rattaché). */
    private Long delaiAvantSignalement(Signalement signalement, List<ActivationBug> toutesActivations) {
        if (signalement.getBugId() == null) {
            return null;
        }
        LocalDateTime activeLe = null;
        for (ActivationBug activation : toutesActivations) {
            boolean concernee = activation.getBugId().equals(signalement.getBugId())
                    && activation.getSessionId().equals(signalement.getSessionId())
                    && !activation.getActiveLe().isAfter(signalement.getSignaleLe());
            if (concernee && (activeLe == null || activation.getActiveLe().isAfter(activeLe))) {
                activeLe = activation.getActiveLe();
            }
        }
        return activeLe == null ? null : Duration.between(activeLe, signalement.getSignaleLe()).getSeconds();
    }

    private Map<String, String> pseudosParJoueur() {
        Map<String, String> resultat = new HashMap<>();
        for (Joueur joueur : joueurs.findAll()) {
            resultat.put(joueur.getId(), joueur.getPseudonyme());
        }
        return resultat;
    }

    private Map<String, String> nomsParBug() {
        Map<String, String> resultat = new HashMap<>();
        for (Bug bug : bugs.findAll()) {
            resultat.put(bug.getId(), bug.getNom());
        }
        return resultat;
    }

    private static String texteOuVide(String texte) {
        return texte == null ? "" : texte;
    }
}
