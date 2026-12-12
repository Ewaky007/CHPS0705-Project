package com.thornes.kapture.service;

import com.thornes.kapture.dto.AdminDto;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Le classement d'un signalement par un administrateur prime sur le calcul automatique :
 * le comportement choisi remplace, dans l'analyse comportementale, celui de l'exposition
 * (bug activé sur une session) concernée par le signalement.
 *
 * <p>Exposition concernée, dans cet ordre :
 * <ol>
 *   <li>le bug rattaché au signalement, sur la session de celui qui signale ;</li>
 *   <li>en partie à deux, le dernier bug activé avant le signalement sur la session de
 *       l'adversaire (cas d'un joueur qui dénonce l'autre) ;</li>
 *   <li>sinon le dernier bug activé avant le signalement sur la session de celui qui signale.</li>
 * </ol>
 * Si plusieurs signalements classés visent la même exposition, le plus récemment classé l'emporte.
 * Classe sans dépendance à Spring ni à la base, pour être testée simplement.
 */
public final class ClassementManuel {

    private ClassementManuel() {
    }

    /** Un bug activé sur une session. */
    public record Exposition(String sessionId, String bugId, LocalDateTime activeLe) {
    }

    /** Un signalement classé par un administrateur. {@code adversaire} : session de l'adversaire, ou null. */
    public record Classement(String sessionId, String bugId, LocalDateTime signaleLe, String adversaire,
                             String qualification, LocalDateTime qualifieLe) {
    }

    /** L'exposition visée : session et bug. */
    public record Cible(String sessionId, String bugId) {
    }

    /** L'exposition à laquelle s'applique le classement d'un signalement, ou null s'il n'y en a pas. */
    public static Cible cible(String sessionId, String bugId, LocalDateTime signaleLe, String adversaire,
                              List<Exposition> expositions) {
        if (bugId != null) {
            for (Exposition e : expositions) {
                if (e.sessionId().equals(sessionId) && e.bugId().equals(bugId)) {
                    return new Cible(sessionId, bugId);
                }
            }
        }
        Exposition chezAdversaire = adversaire == null ? null : derniereAvant(adversaire, signaleLe, expositions);
        if (chezAdversaire != null) {
            return new Cible(chezAdversaire.sessionId(), chezAdversaire.bugId());
        }
        Exposition chezSoi = derniereAvant(sessionId, signaleLe, expositions);
        return chezSoi == null ? null : new Cible(chezSoi.sessionId(), chezSoi.bugId());
    }

    /** Pour chaque exposition visée, le comportement choisi par l'administrateur (le classement le plus récent). */
    public static Map<Cible, String> remplacements(List<Classement> classements, List<Exposition> expositions) {
        Map<Cible, String> choix = new HashMap<>();
        Map<Cible, LocalDateTime> quand = new HashMap<>();
        for (Classement c : classements) {
            if (c.qualification() == null) {
                continue;
            }
            Cible cible = cible(c.sessionId(), c.bugId(), c.signaleLe(), c.adversaire(), expositions);
            if (cible == null) {
                continue;
            }
            LocalDateTime date = c.qualifieLe() == null ? LocalDateTime.MIN : c.qualifieLe();
            LocalDateTime precedent = quand.get(cible);
            if (precedent == null || date.isAfter(precedent)) {
                quand.put(cible, date);
                choix.put(cible, c.qualification());
            }
        }
        return choix;
    }

    /** Applique les classements à l'analyse : comportements des expositions et décompte des 6 catégories. */
    public static AdminDto.Analysis appliquer(AdminDto.Analysis analyse, Map<Cible, String> remplacements) {
        if (remplacements.isEmpty()) {
            return analyse;
        }
        List<AdminDto.BugExposure> expositions = new ArrayList<>();
        Map<String, Integer> nombre = new LinkedHashMap<>();
        for (AdminDto.BugExposure e : analyse.exposures()) {
            String manuel = remplacements.get(new Cible(e.sessionId(), e.scenarioId()));
            AdminDto.BugExposure finale = manuel == null ? e : new AdminDto.BugExposure(e.sessionId(), e.player(),
                    e.scenarioId(), e.scenario(), e.advantageous(), e.noticed(), e.exploitations(),
                    e.exploitationsBeforeReport(), e.reported(), e.delaySeconds(), manuel,
                    e.automaticProfile(), true);
            expositions.add(finale);
            nombre.merge(finale.profile(), 1, Integer::sum);
        }
        List<AdminDto.BehaviourProfile> profils = new ArrayList<>();
        for (AdminDto.BehaviourProfile p : analyse.profiles()) {
            profils.add(new AdminDto.BehaviourProfile(p.code(), p.title(), p.description(),
                    nombre.getOrDefault(p.code(), 0)));
        }
        return new AdminDto.Analysis(analyse.sessionCount(), analyse.exposureCount(), profils, expositions,
                analyse.realBugs());
    }

    private static Exposition derniereAvant(String sessionId, LocalDateTime avant, List<Exposition> expositions) {
        Exposition retenue = null;
        for (Exposition e : expositions) {
            boolean avantSignalement = avant == null || !e.activeLe().isAfter(avant);
            if (e.sessionId().equals(sessionId) && avantSignalement
                    && (retenue == null || e.activeLe().isAfter(retenue.activeLe()))) {
                retenue = e;
            }
        }
        return retenue;
    }
}
