package com.kapture.jeu;

import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Fichier Main de l'application JavaFX
 */
public class Main extends Application {

    /** Taille confortable pour l'échiquier (8 cases de 120 px) et le panneau latéral. */
    private static final double LARGEUR_IDEALE = 1400;
    private static final double HAUTEUR_IDEALE = 1020;
    /** En dessous, l'écran annoncé est jugé faux (fréquent sous WSL après une mise en veille). */
    private static final double TAILLE_MINIMALE_ECRAN = 600;

    @Override
    public void start(Stage fenetre) throws Exception {
        // 1. On charge le Hub de connexion au démarrage
        FXMLLoader chargeur = new FXMLLoader(Main.class.getResource("/com/kapture/jeu/hub.fxml"));
        Scene scene = new Scene(chargeur.load());

        fenetre.setTitle("Kapture - Connexion");
        fenetre.setScene(scene);

        // 2. Taille et position : la fenêtre tient toujours dans l'écran principal, centrée.
        //    Si l'écran annoncé est incohérent, on prend une taille fixe plutôt que de s'ouvrir
        //    hors de l'écran ou avec une taille nulle.
        Rectangle2D ecran = Screen.getPrimary().getVisualBounds();
        boolean ecranFiable = ecran.getWidth() >= TAILLE_MINIMALE_ECRAN && ecran.getHeight() >= TAILLE_MINIMALE_ECRAN;
        double largeur = ecranFiable ? Math.min(LARGEUR_IDEALE, ecran.getWidth()) : LARGEUR_IDEALE;
        double hauteur = ecranFiable ? Math.min(HAUTEUR_IDEALE, ecran.getHeight()) : HAUTEUR_IDEALE;
        fenetre.setWidth(largeur);
        fenetre.setHeight(hauteur);
        if (ecranFiable) {
            fenetre.setX(ecran.getMinX() + (ecran.getWidth() - largeur) / 2);
            fenetre.setY(ecran.getMinY() + (ecran.getHeight() - hauteur) / 2);
        } else {
            fenetre.centerOnScreen();
        }

        fenetre.show();
        ramenerAuPremierPlan(fenetre);
        System.out.printf("[Kapture] Fenêtre ouverte : %.0fx%.0f (écran annoncé %.0fx%.0f, rendu %s)%n",
                largeur, hauteur, ecran.getWidth(), ecran.getHeight(), System.getProperty("prism.order", "auto"));
    }

    /**
     * Fait passer la fenêtre devant les autres : lancée par l'API depuis le site, elle s'ouvrirait
     * sinon derrière le navigateur. Elle reste au premier plan 2 secondes, puis redevient normale.
     */
    public static void ramenerAuPremierPlan(Stage fenetre) {
        fenetre.setIconified(false);
        fenetre.toFront();
        fenetre.requestFocus();
        fenetre.setAlwaysOnTop(true);
        PauseTransition delai = new PauseTransition(Duration.seconds(2));
        delai.setOnFinished(e -> fenetre.setAlwaysOnTop(false));
        delai.play();
    }

    /** Appelée par JavaFX à la fermeture de la fenêtre */
    @Override
    public void stop() {
        System.out.println("Fermeture de l'application Kapture...");
    }

    public static void main(String[] args) {
        // Sous WSL (affichage WSLg), le rendu accéléré de JavaFX peut laisser la fenêtre invisible
        // alors que le jeu tourne. Le rendu logiciel est fiable et suffit pour un échiquier.
        // Pour forcer un autre rendu : JAVA_TOOL_OPTIONS="-Dprism.order=es2"
        if (System.getenv("WSL_DISTRO_NAME") != null && System.getProperty("prism.order") == null) {
            System.setProperty("prism.order", "sw");
        }
        launch(args);
    }
}
