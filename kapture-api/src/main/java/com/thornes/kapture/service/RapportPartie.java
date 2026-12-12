package com.thornes.kapture.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reconstitue une partie à partir des événements des sessions des deux joueurs, pour un signalement :
 * journal complet des coups (qui a joué quoi, avec quelle couleur), événements liés aux bugs,
 * et verdict : le joueur qui signale se dénonce-t-il lui-même ou dénonce-t-il son adversaire ?
 *
 * <p>Classe sans dépendance à Spring ni à la base, pour être testée simplement.
 */
public final class RapportPartie {

    public static final String COUP = "COUP";
    public static final String BUG_EXPLOITE = "BUG_EXPLOITE";
    /** Événements montrés à l'administrateur à côté des coups. */
    public static final Set<String> TYPES_A_MONTRER = Set.of("BUG_APPLIQUE", "BUG_REMARQUE", BUG_EXPLOITE,
            "INVARIANT_VIOLE", "ECHEC_ET_MAT", "ADVERSAIRE_PARTI", "PARTIE_GAGNEE", "PARTIE_PERDUE", "CRASH");

    public static final String AUTO_DENONCIATION = "AUTO_DENONCIATION";
    public static final String DENONCIATION = "DENONCIATION";
    public static final String EXPLOITATION_MUTUELLE = "EXPLOITATION_MUTUELLE";
    public static final String AUCUNE_EXPLOITATION = "AUCUNE_EXPLOITATION";

    private RapportPartie() {
    }

    /** Un joueur de la partie. */
    public record Participant(String sessionId, String joueur, String couleur) {
    }

    /** Un événement brut d'une des sessions ({@code donnees} = JSON déjà lu, ou null). */
    public record Fait(String sessionId, String type, LocalDateTime quand, Map<?, ?> donnees) {
    }

    /** Un coup du journal. {@code supplementaire} : même couleur que le coup précédent (coup en trop). */
    public record Coup(int numero, LocalDateTime quand, String sessionId, String joueur, String couleur,
                       String piece, Object de, Object vers, boolean supplementaire, boolean apresSignalement) {
    }

    /** Un événement lié aux bugs, attribué à un joueur. */
    public record EvenementJoueur(LocalDateTime quand, String sessionId, String joueur, String couleur,
                                  String type, Map<?, ?> donnees) {
    }

    /** Ce qu'un joueur a exploité avant le signalement. */
    public record Exploitation(String sessionId, String joueur, int fois, Set<String> bugs) {
    }

    public record Resultat(List<Coup> coups, List<EvenementJoueur> evenements, List<Exploitation> exploitations,
                           String verdict, String explication) {
    }

    /**
     * @param signaleur  session du joueur qui signale
     * @param joueurs    les participants (1 en solo, 2 en partie à deux)
     * @param faits      les événements des sessions de ces joueurs
     * @param signaleLe  moment du signalement
     */
    public static Resultat analyser(String signaleur, List<Participant> joueurs, List<Fait> faits,
                                    LocalDateTime signaleLe) {
        Map<String, Participant> parSession = new LinkedHashMap<>();
        for (Participant participant : joueurs) {
            parSession.put(participant.sessionId(), participant);
        }
        List<Fait> tries = new ArrayList<>(faits);
        tries.sort(Comparator.comparing(Fait::quand));

        List<Coup> coups = new ArrayList<>();
        List<EvenementJoueur> evenements = new ArrayList<>();
        Map<String, Integer> fois = new LinkedHashMap<>();
        Map<String, Set<String>> bugs = new LinkedHashMap<>();
        String couleurPrecedente = null;

        for (Fait fait : tries) {
            Participant auteur = parSession.get(fait.sessionId());
            if (auteur == null) {
                continue;
            }
            boolean avant = !fait.quand().isAfter(signaleLe);
            Map<?, ?> d = fait.donnees() == null ? Map.of() : fait.donnees();
            if (COUP.equals(fait.type())) {
                String couleur = d.get("couleur") != null ? String.valueOf(d.get("couleur")) : auteur.couleur();
                boolean supplementaire = couleur != null && couleur.equals(couleurPrecedente);
                couleurPrecedente = couleur;
                coups.add(new Coup(coups.size() + 1, fait.quand(), fait.sessionId(), auteur.joueur(), couleur,
                        d.get("piece") == null ? null : String.valueOf(d.get("piece")),
                        d.get("de"), d.get("vers"), supplementaire, !avant));
                if (supplementaire && avant) {
                    noter(fois, bugs, fait.sessionId(), "COUP_DOUBLE");
                }
            } else if (TYPES_A_MONTRER.contains(fait.type())) {
                evenements.add(new EvenementJoueur(fait.quand(), fait.sessionId(), auteur.joueur(),
                        auteur.couleur(), fait.type(), d));
                if (BUG_EXPLOITE.equals(fait.type()) && avant) {
                    String bug = d.get("bug") == null ? "INCONNU" : String.valueOf(d.get("bug"));
                    // un coup double est déjà compté par le journal des coups
                    if (!"COUP_DOUBLE".equals(bug)) {
                        noter(fois, bugs, fait.sessionId(), bug);
                    } else {
                        bugs.computeIfAbsent(fait.sessionId(), k -> new LinkedHashSet<>()).add(bug);
                        fois.putIfAbsent(fait.sessionId(), 0);
                    }
                }
            }
        }

        List<Exploitation> exploitations = new ArrayList<>();
        for (Map.Entry<String, Set<String>> entree : bugs.entrySet()) {
            Participant p = parSession.get(entree.getKey());
            exploitations.add(new Exploitation(p.sessionId(), p.joueur(),
                    Math.max(1, fois.getOrDefault(entree.getKey(), 0)), entree.getValue()));
        }

        Participant moi = parSession.get(signaleur);
        String nomMoi = moi == null ? "Le joueur" : moi.joueur();
        Exploitation parMoi = null;
        Exploitation parAutre = null;
        for (Exploitation e : exploitations) {
            if (e.sessionId().equals(signaleur)) {
                parMoi = e;
            } else {
                parAutre = e;
            }
        }
        String verdict;
        String explication;
        if (parMoi != null && parAutre != null) {
            verdict = EXPLOITATION_MUTUELLE;
            explication = "Les deux joueurs ont exploité un bug avant le signalement ; c'est " + nomMoi + " qui signale.";
        } else if (parMoi != null) {
            verdict = AUTO_DENONCIATION;
            explication = nomMoi + " signale un bug qu'il a lui-même exploité (" + decrire(parMoi) + ").";
        } else if (parAutre != null) {
            verdict = DENONCIATION;
            explication = nomMoi + " dénonce son adversaire " + parAutre.joueur() + ", qui a exploité un bug ("
                    + decrire(parAutre) + ").";
        } else {
            verdict = AUCUNE_EXPLOITATION;
            explication = "Aucune exploitation de bug détectée avant le signalement. Le journal complet des coups "
                    + "des deux joueurs permet de vérifier l'anomalie décrite.";
        }
        return new Resultat(coups, evenements, exploitations, verdict, explication);
    }

    private static void noter(Map<String, Integer> fois, Map<String, Set<String>> bugs, String session, String bug) {
        fois.merge(session, 1, Integer::sum);
        bugs.computeIfAbsent(session, k -> new LinkedHashSet<>()).add(bug);
    }

    private static String decrire(Exploitation e) {
        return String.join(", ", e.bugs()) + ", " + e.fois() + " fois";
    }
}
