package com.thornes.kapture.dto;

import java.util.List;

/** Objets échangés avec le SDK intégré au jeu (corps JSON des requêtes et réponses). */
public final class SdkDto {

    private SdkDto() {
    }

    /** POST /api/v1/sessions */
    /** {@code matchId} et {@code couleur} sont facultatifs : ils relient les deux joueurs d'une même partie. */
    public record DemarrerSession(String joueurId, String jeuId, String matchId, String couleur) {
    }

    public record SessionCreee(String sessionId, String partieId) {
    }

    /** POST /api/v1/sessions/{id}/fin */
    public record FinSession(String resultat) {
    }

    /** Un événement de jeu : {@code horodatage} en millisecondes, {@code data} libre. */
    public record EvenementRecu(String type, Long horodatage, Object data) {
    }

    /** POST /api/v1/evenements/lot */
    public record LotEvenements(String sessionId, List<EvenementRecu> events) {
    }

    public record LotEnregistre(int enregistres) {
    }

    public record SignalementRecu(String joueurId, String sessionId, String categorie,
                                  String description, Long signaleLe) {
    }

    /** POST /api/v1/signalements */
    public record NouveauSignalement(SignalementRecu signalement, List<EvenementRecu> evenementsAvant) {
    }

    public record SignalementCree(String id, String bugId) {
    }

    /** GET /api/v1/sessions/{id}/bugs-actifs */
    public record BugActif(String id, String code, String nom) {
    }
}
