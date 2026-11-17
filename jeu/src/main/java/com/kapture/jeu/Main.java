package com.kapture.jeu;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

/**
 * Fichier Main de l'application JavaFX
 */
public class Main extends Application {

    @Override
    public void start(Stage fenetre) throws Exception {
        // 1. On charge désormais le Hub de connexion au démarrage
        FXMLLoader chargeur = new FXMLLoader(Main.class.getResource("/com/kapture/jeu/hub.fxml"));
        Scene scene = new Scene(chargeur.load());

        fenetre.setTitle("Kapture - Connexion");
        fenetre.setScene(scene);

        // 2. Forçage de la mise en plein écran (tu peux le garder)
        Rectangle2D ecran = Screen.getPrimary().getVisualBounds();
        fenetre.setX(ecran.getMinX());
        fenetre.setY(ecran.getMinY());
        fenetre.setWidth(ecran.getWidth());
        fenetre.setHeight(ecran.getHeight());

        fenetre.show();
    }

    /** Appelée par JavaFX à la fermeture de la fenêtre */
    @Override
    public void stop() {
        System.out.println("Fermeture de l'application Kapture...");
        // Note : L'arrêt propre de la session API (controleur.fermer()) 
        // devra être géré plus tard quand on branchera le SDK.
    }

    public static void main(String[] args) {
        launch();
    }
}