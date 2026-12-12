package com.kapture.jeu;

/**
 * Réglages de la liaison entre le jeu et l'API Kapture.
 * Chaque valeur se change par une variable d'environnement, par exemple :
 * <pre>
 * KAPTURE_API_URL=http://192.168.1.20:8080 mvn javafx:run
 * </pre>
 * Le joueur s'identifie avec son compte Kapture dans l'écran de connexion du jeu.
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

    /** Adresse du canal des parties à deux joueurs, fourni par l'API : ws://.../ws/partie */
    public static String partieUrl() {
        String api = apiUrl();
        String base = api.endsWith("/") ? api.substring(0, api.length() - 1) : api;
        return base.replaceFirst("^http", "ws") + "/ws/partie";
    }

    /**
     * Jeton à usage unique donné par l'API quand le joueur lance le jeu depuis le site
     * (variable KAPTURE_JETON) : le jeu se connecte alors tout seul. Null si lancé à la main.
     */
    public static String jetonLancement() {
        String jeton = System.getenv("KAPTURE_JETON");
        return (jeton == null || jeton.isBlank()) ? null : jeton.trim();
    }

    /** Adresse de la page de création de compte (variable KAPTURE_WEB_URL, par défaut http://localhost:5173). */
    public static String inscriptionUrl() {
        return lire("KAPTURE_WEB_URL", "http://localhost:5173") + "/inscription";
    }

    public static int tempsPartieSecondes() {
        try {
            return Math.max(1, Integer.parseInt(lire("KAPTURE_TEMPS_PARTIE", "600")));
        } catch (NumberFormatException e) {
            return 600;
        }
    }

    /**
     * Si {@code KAPTURE_BUG_CHRONO_NEGATIF=true}, la fin du temps n'arrête pas la partie :
     * le chrono passe en négatif pour déclencher l'anomalie {@code CHRONO_NEGATIF} en démo.
     */
    public static boolean bugChronoNegatifActif() {
        return Boolean.parseBoolean(lire("KAPTURE_BUG_CHRONO_NEGATIF", "false"));
    }

    private static String lire(String nom, String valeurParDefaut) {
        String valeur = System.getenv(nom);
        return (valeur == null || valeur.isBlank()) ? valeurParDefaut : valeur.trim();
    }
}
