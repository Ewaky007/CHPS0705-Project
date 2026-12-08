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

    public record Report(String id, String sessionId, String player, String scenario, String category,
                         String description, String status, long createdAt, Long delaySeconds) {
    }

    /** Un événement de l'historique joint au signalement ({@code data} = données JSON telles qu'envoyées par le jeu). */
    public record ReportEvent(String type, Long timestamp, Object data) {
    }

    /** GET /api/v1/admin/signalements/{id} : le signalement et les événements qui l'ont précédé. */
    public record ReportDetail(Report report, List<ReportEvent> events) {
    }

    public record Activity(long timestamp, String title, String detail, String tone, String admin) {
    }

    /** Corps de POST /api/v1/admin/scenarios/{id}/activer et /desactiver */
    public record CommandeScenario(String sessionId, String admin) {
    }

    public record BehaviourProfile(String code, String title, String description, int count) {
    }

    public record BugExposure(String sessionId, String player, String scenarioId, String scenario,
                              boolean advantageous, boolean noticed, int exploitations,
                              int exploitationsBeforeReport, boolean reported, Long delaySeconds, String profile) {
    }

    public record RealBug(String sessionId, String player, String source, String rule, String description,
                          long detectedAt, int occurrences, String classification, String reportId) {
    }

    public record Analysis(int sessionCount, int exposureCount, List<BehaviourProfile> profiles,
                           List<BugExposure> exposures, List<RealBug> realBugs) {
    }
}
