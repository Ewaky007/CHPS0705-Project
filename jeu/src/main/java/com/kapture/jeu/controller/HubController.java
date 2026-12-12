package com.kapture.jeu.controller;

import com.kapture.jeu.KaptureConfig;
import com.kapture.jeu.network.ReseauClient;
import com.kapture.sdk.KaptureAuth;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

/**
 * Écran d'accueil : le bêta-testeur se connecte avec son compte Kapture,
 * puis attend un adversaire via le serveur de parties de l'API.
 */
public class HubController {

    @FXML private TextField champPseudo;
    @FXML private PasswordField champMotDePasse;
    @FXML private Button boutonJouer;
    @FXML private Label labelMessage;
    @FXML private Label labelInscription;

    private Stage fenetreActuelle;
    private KaptureAuth.Compte compte;
    private ReseauClient reseau;

    @FXML
    public void initialize() {
        labelInscription.setText("Pas encore de compte ? Créez-le sur " + KaptureConfig.inscriptionUrl());
    }

    @FXML
    public void actionConnexion(ActionEvent event) {
        String identifiant = champPseudo.getText() == null ? "" : champPseudo.getText().trim();
        String motDePasse = champMotDePasse.getText() == null ? "" : champMotDePasse.getText();
        if (identifiant.isEmpty() || motDePasse.isEmpty()) {
            labelMessage.setText("Saisissez votre identifiant et votre mot de passe.");
            return;
        }
        fenetreActuelle = (Stage) ((Node) event.getSource()).getScene().getWindow();
        verrouiller(true, "Connexion...");

        // La vérification du compte se fait hors du fil graphique pour ne pas figer la fenêtre
        Thread connexion = new Thread(() -> {
            try {
                KaptureAuth.Compte connecte = KaptureAuth.connecter(KaptureConfig.apiUrl(), identifiant, motDePasse);
                Platform.runLater(() -> chercherAdversaire(connecte));
            } catch (KaptureAuth.EchecConnexion e) {
                Platform.runLater(() -> echecConnexion(e.getMessage()));
            }
        }, "kapture-connexion");
        connexion.setDaemon(true);
        connexion.start();
    }

    private void chercherAdversaire(KaptureAuth.Compte connecte) {
        compte = connecte;
        boutonJouer.setText("Recherche d'un adversaire...");
        labelMessage.setText("Connecté en tant que " + compte.identifiant() + " (" + compte.joueurId() + ")");
        reseau = new ReseauClient(KaptureConfig.partieUrl(), this, compte.identifiant());
    }

    /** Affiche une erreur et rend la main au joueur. */
    public void echecConnexion(String message) {
        compte = null;
        reseau = null;
        labelMessage.setText(message);
        verrouiller(false, "JOUER");
    }

    private void verrouiller(boolean verrou, String texteBouton) {
        champPseudo.setDisable(verrou);
        champMotDePasse.setDisable(verrou);
        boutonJouer.setDisable(verrou);
        boutonJouer.setText(texteBouton);
    }

    public void transitionVersJeu(String couleurAttribuee, String pseudoAdversaire, ReseauClient reseau) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/kapture/jeu/game.fxml"));
            Parent root = loader.load();

            GameController gameController = loader.getController();
            reseau.setGameController(gameController);
            gameController.configurerPartieReseau(couleurAttribuee, compte.identifiant(), compte.joueurId(),
                    pseudoAdversaire, reseau);

            fenetreActuelle.setOnHidden(e -> gameController.fermer());
            fenetreActuelle.setTitle("Kapture - Échecs (" + compte.identifiant() + " - " + couleurAttribuee + ")");
            fenetreActuelle.setScene(new Scene(root));
        } catch (Exception e) {
            e.printStackTrace();
            echecConnexion("Impossible d'ouvrir la partie : " + e.getMessage());
        }
    }
}
