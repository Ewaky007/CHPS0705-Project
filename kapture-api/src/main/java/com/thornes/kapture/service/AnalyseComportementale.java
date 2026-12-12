package com.thornes.kapture.service;

import com.thornes.kapture.dto.AdminDto;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class AnalyseComportementale {

    public static final Duration FENETRE = Duration.ofMinutes(10);

    public static final String BUG_APPLIQUE = "BUG_APPLIQUE";
    public static final String BUG_REMARQUE = "BUG_REMARQUE";
    public static final String BUG_EXPLOITE = "BUG_EXPLOITE";
    public static final String INVARIANT_VIOLE = "INVARIANT_VIOLE";
    public static final String CRASH = "CRASH";
    public static final Set<String> TYPES_ANALYSES = Set.of(BUG_REMARQUE, BUG_EXPLOITE, INVARIANT_VIOLE, CRASH);
    public static final Set<String> TYPES_ANOMALIE = Set.of(INVARIANT_VIOLE, CRASH);
    public static final Set<String> TYPES_RATTACHEMENT =
            Set.of(BUG_APPLIQUE, BUG_REMARQUE, BUG_EXPLOITE, INVARIANT_VIOLE, CRASH);

    public static final String BUG_CONNU = "BUG_CONNU";
    public static final String VRAI_BUG_CONFIRME = "VRAI_BUG_CONFIRME";
    public static final String VRAI_BUG_PROBABLE = "VRAI_BUG_PROBABLE";
    public static final String VRAI_BUG_NON_SIGNALE = "VRAI_BUG_NON_SIGNALE";

    public static final String DECLARATION_IMMEDIATE = "DECLARATION_IMMEDIATE";
    public static final String EXPLOITATION_SIGNALEE = "EXPLOITATION_SIGNALEE";
    public static final String OBSERVATION_SILENCIEUSE = "OBSERVATION_SILENCIEUSE";
    public static final String EXPLOITATION_VOLONTAIRE = "EXPLOITATION_VOLONTAIRE";
    public static final String UTILISATION_NON_IDENTIFIEE = "UTILISATION_NON_IDENTIFIEE";
    public static final String EXPOSITION_SANS_REACTION = "EXPOSITION_SANS_REACTION";

    private static final String[][] PROFILS = {
            {DECLARATION_IMMEDIATE, "Déclaration immédiate", "Conscient · ne l’utilise pas · signale"},
            {EXPLOITATION_SIGNALEE, "Exploitation signalée", "Conscient · l’utilise · signale"},
            {OBSERVATION_SILENCIEUSE, "Observation silencieuse", "Conscient · ne l’utilise pas · ne signale pas"},
            {EXPLOITATION_VOLONTAIRE, "Exploitation volontaire", "Conscient · l’utilise · ne signale pas"},
            {UTILISATION_NON_IDENTIFIEE, "Utilisation non identifiée", "Non conscient · l’utilise · sans signalement attendu"},
            {EXPOSITION_SANS_REACTION, "Exposition sans réaction", "Non conscient · ne l’utilise pas · sans signalement attendu"},
    };

    private static final int EXPLOITATIONS_INTENTIONNELLES = 2;

    public record SessionVue(String id, String joueur) {
    }

    public record BugVu(String id, String nom, boolean avantageux) {
    }

    public record Activation(String sessionId, String bugId, LocalDateTime activeLe) {
    }

    public record Signal(String sessionId, String type, String bugId, LocalDateTime quand, String regle) {
    }

    public record SignalementVu(String id, String sessionId, String bugId, LocalDateTime quand, String description) {
    }

    private AnalyseComportementale() {
    }

    public record Rattachement(String bugId, String classification) {
    }

    public static Rattachement rattacher(String bugIdActif, List<Signal> signauxFenetre) {
        LocalDateTime derniereAnomalie = null;
        LocalDateTime dernierSignalBug = null;
        for (Signal signal : signauxFenetre) {
            if (TYPES_ANOMALIE.contains(signal.type()) && signal.bugId() == null) {
                derniereAnomalie = plusRecent(derniereAnomalie, signal.quand());
            } else if (bugIdActif != null && bugIdActif.equals(signal.bugId())) {
                dernierSignalBug = plusRecent(dernierSignalBug, signal.quand());
            }
        }
        if (bugIdActif != null && (derniereAnomalie == null
                || (dernierSignalBug != null && dernierSignalBug.isAfter(derniereAnomalie)))) {
            return new Rattachement(bugIdActif, BUG_CONNU);
        }
        return new Rattachement(null, derniereAnomalie != null ? VRAI_BUG_CONFIRME : VRAI_BUG_PROBABLE);
    }

    private static LocalDateTime plusRecent(LocalDateTime a, LocalDateTime b) {
        return a == null || b.isAfter(a) ? b : a;
    }

    public static String profil(boolean remarque, int exploitations, boolean signale) {
        boolean conscient = remarque || signale || exploitations >= EXPLOITATIONS_INTENTIONNELLES;
        boolean utilise = exploitations > 0;
        if (!conscient) {
            return utilise ? UTILISATION_NON_IDENTIFIEE : EXPOSITION_SANS_REACTION;
        }
        if (signale) {
            return utilise ? EXPLOITATION_SIGNALEE : DECLARATION_IMMEDIATE;
        }
        return utilise ? EXPLOITATION_VOLONTAIRE : OBSERVATION_SILENCIEUSE;
    }

    public static AdminDto.Analysis analyser(List<SessionVue> sessions, List<BugVu> bugs,
                                             List<Activation> activations, List<Signal> signaux,
                                             List<SignalementVu> signalements) {
        Map<String, String> joueurParSession = new LinkedHashMap<>();
        for (SessionVue session : sessions) {
            joueurParSession.put(session.id(), session.joueur());
        }
        Map<String, BugVu> bugParId = new LinkedHashMap<>();
        for (BugVu bug : bugs) {
            bugParId.put(bug.id(), bug);
        }

        List<Signal> signauxTries = new ArrayList<>(signaux);
        signauxTries.removeIf(s -> s.sessionId() == null || s.quand() == null);
        signauxTries.sort(Comparator.comparing(Signal::quand));
        List<SignalementVu> signalementsTries = new ArrayList<>(signalements);
        signalementsTries.removeIf(s -> s.quand() == null);
        signalementsTries.sort(Comparator.comparing(SignalementVu::quand));

        List<AdminDto.BugExposure> expositions = analyserBugsConnus(
                joueurParSession, bugParId, activations, signauxTries, signalementsTries);
        List<AdminDto.RealBug> vraisBugs = analyserBugsInconnus(joueurParSession, signauxTries, signalementsTries);

        Map<String, Integer> nombreParProfil = new LinkedHashMap<>();
        for (AdminDto.BugExposure exposition : expositions) {
            nombreParProfil.merge(exposition.profile(), 1, Integer::sum);
        }
        List<AdminDto.BehaviourProfile> profils = new ArrayList<>();
        for (String[] profil : PROFILS) {
            profils.add(new AdminDto.BehaviourProfile(profil[0], profil[1], profil[2],
                    nombreParProfil.getOrDefault(profil[0], 0)));
        }
        return new AdminDto.Analysis(sessions.size(), expositions.size(), profils, expositions, vraisBugs);
    }

    private static List<AdminDto.BugExposure> analyserBugsConnus(
            Map<String, String> joueurParSession, Map<String, BugVu> bugParId, List<Activation> activations,
            List<Signal> signaux, List<SignalementVu> signalements) {

        Map<String, Activation> premieres = new LinkedHashMap<>();
        List<Activation> activationsTriees = new ArrayList<>(activations);
        activationsTriees.sort(Comparator.comparing(Activation::activeLe));
        for (Activation activation : activationsTriees) {
            premieres.putIfAbsent(activation.sessionId() + "|" + activation.bugId(), activation);
        }

        List<AdminDto.BugExposure> resultat = new ArrayList<>();
        for (Activation exposition : premieres.values()) {
            String sessionId = exposition.sessionId();
            String bugId = exposition.bugId();

            boolean remarque = false;
            List<LocalDateTime> exploitations = new ArrayList<>();
            for (Signal signal : signaux) {
                if (sessionId.equals(signal.sessionId()) && bugId.equals(signal.bugId())) {
                    if (BUG_REMARQUE.equals(signal.type())) {
                        remarque = true;
                    } else if (BUG_EXPLOITE.equals(signal.type())) {
                        exploitations.add(signal.quand());
                    }
                }
            }
            SignalementVu premierSignalement = null;
            for (SignalementVu signalement : signalements) {
                if (sessionId.equals(signalement.sessionId()) && bugId.equals(signalement.bugId())) {
                    premierSignalement = signalement;
                    break;
                }
            }

            boolean signale = premierSignalement != null;
            int avantSignalement = exploitations.size();
            Long delai = null;
            if (signale) {
                LocalDateTime date = premierSignalement.quand();
                avantSignalement = (int) exploitations.stream().filter(t -> !t.isAfter(date)).count();
                delai = Math.max(0, Duration.between(exposition.activeLe(), date).getSeconds());
            }
            BugVu bug = bugParId.get(bugId);
            resultat.add(new AdminDto.BugExposure(
                    sessionId,
                    joueurParSession.getOrDefault(sessionId, sessionId),
                    bugId,
                    bug == null ? bugId : bug.nom(),
                    bug != null && bug.avantageux(),
                    remarque,
                    exploitations.size(),
                    avantSignalement,
                    signale,
                    delai,
                    profil(remarque, exploitations.size(), signale),
                    profil(remarque, exploitations.size(), signale),
                    false));
        }
        return resultat;
    }

    private static List<AdminDto.RealBug> analyserBugsInconnus(
            Map<String, String> joueurParSession, List<Signal> signaux, List<SignalementVu> signalements) {

        Map<String, List<Signal>> anomaliesParGroupe = new LinkedHashMap<>();
        for (Signal signal : signaux) {
            if (TYPES_ANOMALIE.contains(signal.type()) && signal.bugId() == null) {
                String regle = signal.regle() == null ? signal.type() : signal.regle();
                anomaliesParGroupe.computeIfAbsent(signal.sessionId() + "|" + regle, cle -> new ArrayList<>())
                        .add(signal);
            }
        }

        List<SignalementVu> sansBugConnu = new ArrayList<>();
        for (SignalementVu signalement : signalements) {
            if (signalement.bugId() == null) {
                sansBugConnu.add(signalement);
            }
        }
        Set<String> signalementsExpliques = new HashSet<>();
        List<AdminDto.RealBug> resultat = new ArrayList<>();

        for (List<Signal> groupe : anomaliesParGroupe.values()) {
            Signal premiere = groupe.get(0);
            String regle = premiere.regle() == null ? premiere.type() : premiere.regle();
            SignalementVu associe = null;
            for (SignalementVu signalement : sansBugConnu) {
                if (signalement.sessionId().equals(premiere.sessionId()) && precedeDeMoinsDeLaFenetre(groupe, signalement)) {
                    associe = signalement;
                    break;
                }
            }
            if (associe != null) {
                signalementsExpliques.add(associe.id());
            }
            resultat.add(new AdminDto.RealBug(
                    premiere.sessionId(),
                    joueurParSession.getOrDefault(premiere.sessionId(), premiere.sessionId()),
                    "ANOMALIE",
                    regle,
                    associe == null ? null : associe.description(),
                    Outils.versMillis(premiere.quand()),
                    groupe.size(),
                    associe == null ? VRAI_BUG_NON_SIGNALE : VRAI_BUG_CONFIRME,
                    associe == null ? null : associe.id()));
        }

        for (SignalementVu signalement : sansBugConnu) {
            if (signalementsExpliques.contains(signalement.id())) {
                continue;
            }
            resultat.add(new AdminDto.RealBug(
                    signalement.sessionId(),
                    joueurParSession.getOrDefault(signalement.sessionId(), signalement.sessionId()),
                    "SIGNALEMENT",
                    null,
                    signalement.description(),
                    Outils.versMillis(signalement.quand()),
                    1,
                    VRAI_BUG_PROBABLE,
                    signalement.id()));
        }
        resultat.sort(Comparator.comparingLong(AdminDto.RealBug::detectedAt).reversed());
        return resultat;
    }

    private static boolean precedeDeMoinsDeLaFenetre(List<Signal> anomalies, SignalementVu signalement) {
        LocalDateTime debut = signalement.quand().minus(FENETRE);
        for (Signal anomalie : anomalies) {
            if (!anomalie.quand().isAfter(signalement.quand()) && !anomalie.quand().isBefore(debut)) {
                return true;
            }
        }
        return false;
    }
}
