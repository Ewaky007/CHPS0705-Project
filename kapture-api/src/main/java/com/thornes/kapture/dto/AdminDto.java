package com.thornes.kapture.dto;

import java.util.List;

/**
 * Objets renvoyés à l'interface d'administration.
 * Les dates sont des horodatages en millisecondes (epoch) ; la mise en forme est faite côté frontend.
 */
public final class AdminDto {

    private AdminDto() {
    }

    public record Scenario(String id, String code, String name, String description, String category,
                           String severity, boolean advantageous, boolean active, int activations,
                           int sessions, int reports, List<String> activeSessions) {
    }

    public record Session(String id, String player, String game, long startedAt, Long endedAt,
                          String status, List<String> scenarios, long events, int reports) {
    }

    /**
     * Un signalement. {@code color} : couleur du joueur qui signale ; {@code opponent} : son adversaire
     * (null en partie solo) ; {@code classification} : rattachement automatique de la détection ;
     * {@code qualification}, {@code note}, {@code qualifiedBy}, {@code qualifiedAt} : classement par un administrateur.
     */
    public record Report(String id, String sessionId, String player, String scenario, String category,
                         String description, String status, long createdAt, Long delaySeconds,
                         String color, String opponent, String classification, String qualification,
                         String note, String qualifiedBy, Long qualifiedAt) {
    }

    /** Un joueur de la partie du signalement. */
    public record Participant(String sessionId, String player, String color, boolean reporter) {
    }

    /** Un coup du journal de la partie. {@code extra} : coup joué en trop (même couleur que le précédent). */
    public record Move(int number, long timestamp, String player, String color, String piece,
                       Object from, Object to, boolean extra, boolean afterReport) {
    }

    /** Un événement lié aux bugs, attribué à un joueur. */
    public record GameEvent(long timestamp, String player, String color, String type, Object data) {
    }

    /** Ce qu'un joueur a exploité avant le signalement. */
    public record Exploit(String player, int times, List<String> bugs) {
    }

    /** Verdict : AUTO_DENONCIATION, DENONCIATION, EXPLOITATION_MUTUELLE ou AUCUNE_EXPLOITATION. */
    public record Verdict(String code, String explanation, List<Exploit> exploits) {
    }

    /** Corps de PUT /api/v1/admin/signalements/{id}/qualification */
    public record Qualification(String status, String qualification, String note) {
    }

    /** Un événement de l'historique joint au signalement ({@code data} = données JSON telles qu'envoyées par le jeu). */
    public record ReportEvent(String type, Long timestamp, Object data) {
    }

    /** GET /api/v1/admin/signalements/{id} : le signalement et les événements qui l'ont précédé. */
    /** Exposition de l'analyse comportementale à laquelle s'applique le classement d'un signalement. */
    public record AnalysisTarget(String sessionId, String player, String scenarioId, String scenario) {
    }

    public record ReportDetail(Report report, List<ReportEvent> events, List<Participant> players,
                               List<Move> moves, List<GameEvent> gameEvents, Verdict verdict,
                               AnalysisTarget analysisTarget) {
    }

    public record Activity(long timestamp, String title, String detail, String tone, String admin) {
    }

    /** Corps de POST /api/v1/admin/scenarios/{id}/activer et /desactiver */
    public record CommandeScenario(String sessionId) {
    }

    public record BehaviourProfile(String code, String title, String description, int count) {
    }

    /**
     * Un bug activé sur une session. {@code profile} : comportement retenu ; {@code automaticProfile} :
     * comportement calculé ; {@code manual} : vrai si un administrateur l'a classé (son choix prime).
     */
    public record BugExposure(String sessionId, String player, String scenarioId, String scenario,
                              boolean advantageous, boolean noticed, int exploitations,
                              int exploitationsBeforeReport, boolean reported, Long delaySeconds, String profile,
                              String automaticProfile, boolean manual) {
    }

    public record RealBug(String sessionId, String player, String source, String rule, String description,
                          long detectedAt, int occurrences, String classification, String reportId) {
    }

    public record Analysis(int sessionCount, int exposureCount, List<BehaviourProfile> profiles,
                           List<BugExposure> exposures, List<RealBug> realBugs) {
    }
}
