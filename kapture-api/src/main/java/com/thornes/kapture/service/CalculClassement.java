package com.thornes.kapture.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Classement des joueurs sur les parties à deux.
 *
 * <p>Règles : 1 point pour une victoire (mat de l'adversaire, ou adversaire qui abandonne) ;
 * 0 point pour un match nul ou une défaite. Une partie encore en cours n'est pas comptée.
 * Classe sans dépendance à Spring ni à la base, pour être testée simplement.
 */
public final class CalculClassement {

    public static final String VICTOIRE = "VICTOIRE";
    public static final String DEFAITE = "DEFAITE";
    public static final String NUL = "NUL";
    public static final String ABANDON = "ABANDON";

    private CalculClassement() {
    }

    /** La session d'un joueur dans une partie à deux. {@code resultat} null = pas encore terminée. */
    public record Participation(String matchId, String joueurId, String resultat, LocalDateTime fin) {
    }

    /** Une ligne du classement. */
    public record Ligne(int rang, String joueurId, int parties, int victoires, int nuls, int defaites, int points) {
    }

    private enum Issue { VICTOIRE, NUL, DEFAITE }

    public static List<Ligne> calculer(List<Participation> participations) {
        Map<String, List<Participation>> parMatch = new LinkedHashMap<>();
        for (Participation p : participations) {
            if (p.matchId() != null) {
                parMatch.computeIfAbsent(p.matchId(), k -> new ArrayList<>()).add(p);
            }
        }
        Map<String, int[]> stats = new LinkedHashMap<>(); // parties, victoires, nuls, défaites
        for (List<Participation> partie : parMatch.values()) {
            if (partie.size() != 2) {
                continue;
            }
            Participation a = partie.get(0);
            Participation b = partie.get(1);
            Issue issueA = issue(a, b);
            if (issueA == null) {
                continue; // partie en cours ou résultat incohérent
            }
            noter(stats, a.joueurId(), issueA);
            noter(stats, b.joueurId(), inverse(issueA));
        }

        List<Map.Entry<String, int[]>> tries = new ArrayList<>(stats.entrySet());
        tries.sort(Comparator.<Map.Entry<String, int[]>>comparingInt(e -> -e.getValue()[1])
                .thenComparingInt(e -> e.getValue()[3])
                .thenComparing(Map.Entry::getKey));
        List<Ligne> lignes = new ArrayList<>();
        int rang = 0;
        int pointsPrecedents = -1;
        for (int i = 0; i < tries.size(); i++) {
            int[] s = tries.get(i).getValue();
            if (s[1] != pointsPrecedents) {
                rang = i + 1; // ex aequo : même rang
                pointsPrecedents = s[1];
            }
            lignes.add(new Ligne(rang, tries.get(i).getKey(), s[0], s[1], s[2], s[3], s[1]));
        }
        return lignes;
    }

    /** Issue de la partie pour le joueur {@code moi}, ou null si elle n'est pas terminée. */
    private static Issue issue(Participation moi, Participation autre) {
        String r1 = moi.resultat();
        String r2 = autre.resultat();
        if (VICTOIRE.equals(r1)) {
            return Issue.VICTOIRE;
        }
        if (VICTOIRE.equals(r2)) {
            return Issue.DEFAITE;
        }
        if (NUL.equals(r1) || NUL.equals(r2)) {
            return Issue.NUL;
        }
        if (DEFAITE.equals(r1)) {
            return Issue.DEFAITE;
        }
        if (DEFAITE.equals(r2)) {
            return Issue.VICTOIRE;
        }
        // Abandons : celui qui est parti le premier perd
        boolean moiParti = ABANDON.equals(r1);
        boolean autreParti = ABANDON.equals(r2);
        if (moiParti && !autreParti) {
            return Issue.DEFAITE;
        }
        if (autreParti && !moiParti) {
            return Issue.VICTOIRE;
        }
        if (moiParti) {
            if (moi.fin() == null || autre.fin() == null || moi.fin().equals(autre.fin())) {
                return null;
            }
            return moi.fin().isBefore(autre.fin()) ? Issue.DEFAITE : Issue.VICTOIRE;
        }
        return null;
    }

    private static Issue inverse(Issue i) {
        return i == Issue.VICTOIRE ? Issue.DEFAITE : i == Issue.DEFAITE ? Issue.VICTOIRE : Issue.NUL;
    }

    private static void noter(Map<String, int[]> stats, String joueur, Issue issue) {
        int[] s = stats.computeIfAbsent(joueur, k -> new int[4]);
        s[0]++;
        if (issue == Issue.VICTOIRE) {
            s[1]++;
        } else if (issue == Issue.NUL) {
            s[2]++;
        } else {
            s[3]++;
        }
    }
}
