package com.kapture.jeu;

import com.kapture.jeu.controller.GameController;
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

    private GameController controleur;

    @Override
    public void start(Stage fenetre) throws Exception {
        FXMLLoader chargeur = new FXMLLoader(Main.class.getResource("game.fxml"));
        Scene scene = new Scene(chargeur.load());
        controleur = chargeur.getController();

        fenetre.setTitle("Kapture - Échecs");
        fenetre.setScene(scene);

        // Forçage de la mise en plein écran
        Rectangle2D ecran = Screen.getPrimary().getVisualBounds();
        fenetre.setX(ecran.getMinX());
        fenetre.setY(ecran.getMinY());
        fenetre.setWidth(ecran.getWidth());
        fenetre.setHeight(ecran.getHeight());

        fenetre.show();
    }

    /** Appelée par JavaFX à la fermeture de la fenêtre : clôt la session Kapture. */
    @Override
    public void stop() {
        if (controleur != null) {
            controleur.fermer();
        }
    }

    public static void main(String[] args) {
        launch();
    }
}
