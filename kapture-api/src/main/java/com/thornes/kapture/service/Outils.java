package com.thornes.kapture.service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

/** Petites fonctions utilitaires partagées par les services. */
public final class Outils {

    private Outils() {
    }

    /** Identifiant court, ex. {@code SES-3F9A1C2B} (12 caractères, la base en accepte 20). */
    public static String nouvelId(String prefixe) {
        return prefixe + "-" + hexa().substring(0, 8);
    }

    /** Identifiant long (20 caractères) pour les tables à fort volume, ex. les événements. */
    public static String nouvelIdLong(String prefixe) {
        return prefixe + "-" + hexa().substring(0, 16);
    }

    private static String hexa() {
        return UUID.randomUUID().toString().replace("-", "").toUpperCase();
    }

    public static long versMillis(LocalDateTime date) {
        return date.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    public static Long versMillisOuNull(LocalDateTime date) {
        return date == null ? null : versMillis(date);
    }

    /** Convertit un horodatage en millisecondes ; renvoie l'heure courante s'il est absent. */
    public static LocalDateTime depuisMillis(Long millis) {
        if (millis == null || millis <= 0) {
            return LocalDateTime.now();
        }
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());
    }

    public static boolean vide(String texte) {
        return texte == null || texte.isBlank();
    }

    public static String tronquer(String texte, int longueurMax) {
        if (texte == null || texte.length() <= longueurMax) {
            return texte;
        }
        return texte.substring(0, longueurMax);
    }
}
