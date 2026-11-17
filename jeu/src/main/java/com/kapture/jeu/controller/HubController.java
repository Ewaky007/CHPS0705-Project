package com.kapture.jeu.controller;

import com.kapture.jeu.network.ReseauClient;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

public class HubController {

    @FXML private TextField champPseudo;
    @FXML private Button boutonJouer;
    private Stage fenetreActuelle;
    public static String pseudoActuel;

    @FXML
    public void actionConnexion(ActionEvent event) {
        pseudoActuel = champPseudo.getText();
        if (pseudoActuel == null || pseudoActuel.trim().isEmpty()) return;

        champPseudo.setDisable(true);
        boutonJouer.setText("Recherche d'un adversaire...");
        boutonJouer.setDisable(true);

        fenetreActuelle = (Stage) ((Node) event.getSource()).getScene().getWindow();

        new ReseauClient("ws://localhost:8081", this, pseudoActuel.trim());
    }

    public void transitionVersJeu(String couleurAttribuee, String pseudoAdversaire, ReseauClient reseau) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/kapture/jeu/game.fxml"));
            Parent root = loader.load();

            GameController gameController = loader.getController();
            reseau.setGameController(gameController);
            gameController.configurerPartieReseau(couleurAttribuee, pseudoActuel.trim(), pseudoAdversaire, reseau);

            fenetreActuelle.setOnHidden(e -> gameController.fermer());
            fenetreActuelle.setTitle("Kapture - Échecs (" + pseudoActuel.trim() + " - " + couleurAttribuee + ")");
            fenetreActuelle.setScene(new Scene(root));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}