package com.kapture.jeu;

/**
 * Réglages de la liaison entre le jeu et l'API Kapture.
 * Chaque valeur se change par une variable d'environnement, par exemple :
 * <pre>
 * KAPTURE_JOUEUR=JOU-002 mvn javafx:run
 * </pre>
 */
public final class KaptureConfig {

    /** Identifiant du jeu dans la base Kapture (table jeu). */
    public static final String JEU_ID = "ECHECS";

    // Codes des bugs expérimentaux que ce jeu sait appliquer.
    // Ils doivent correspondre à la colonne "code" de la table bug (voir DonneesInitiales côté API).
    public static final String BUG_CHRONO_FIGE = "CHRONO_FIGE";
    public static final String BUG_COUP_DOUBLE = "COUP_DOUBLE";
    public static final String BUG_REINES_INVISIBLES = "REINES_INVISIBLES";

    private KaptureConfig() {
    }

    /** Adresse de l'API (variable KAPTURE_API_URL, par défaut http://localhost:8080). */
    public static String apiUrl() {
        return lire("KAPTURE_API_URL", "http://localhost:8080");
    }

    /** Identifiant du bêta-testeur (variable KAPTURE_JOUEUR, par défaut JOU-001). */
    public static String joueurId() {
        return lire("KAPTURE_JOUEUR", "JOU-001");
    }

    public static int tempsPartieSecondes() {
        try {
            return Math.max(1, Integer.parseInt(lire("KAPTURE_TEMPS_PARTIE", "600")));
        } catch (NumberFormatException e) {
            return 600;
        }
    }

    private static String lire(String nom, String valeurParDefaut) {
        String valeur = System.getenv(nom);
        return (valeur == null || valeur.isBlank()) ? valeurParDefaut : valeur.trim();
    }
}
