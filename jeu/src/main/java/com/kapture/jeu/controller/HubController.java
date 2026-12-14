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
    @FXML private Button boutonChangerCompte;

    private Stage fenetreActuelle;
    private KaptureAuth.Compte compte;
    private ReseauClient reseau;

    /** Vrai une fois le jeton de lancement utilisé : il ne sert qu'une fois. */
    private static boolean jetonUtilise = false;

    @FXML
    public void initialize() {
        labelInscription.setText("Pas encore de compte ? Créez-le sur " + KaptureConfig.inscriptionUrl());
        String jeton = KaptureConfig.jetonLancement();
        if (jeton != null && !jetonUtilise) {
            jetonUtilise = true;
            connexionAutomatique(jeton);
        }
    }

    /** Jeu lancé depuis le site : connexion avec le jeton reçu, puis attente directe d'un adversaire. */
    private void connexionAutomatique(String jeton) {
        verrouiller(true, "Connexion automatique...");
        Thread connexion = new Thread(() -> {
            try {
                KaptureAuth.Compte connecte = KaptureAuth.connecterParJeton(KaptureConfig.apiUrl(), jeton);
                Platform.runLater(() -> {
                    champPseudo.setText(connecte.identifiant());
                    chercherAdversaire(connecte);
                });
            } catch (KaptureAuth.EchecConnexion e) {
                Platform.runLater(() -> echecConnexion(e.getMessage()));
            }
        }, "kapture-connexion-auto");
        connexion.setDaemon(true);
        connexion.start();
    }

    /**
     * Retour à l'accueil après une partie : le joueur reste connecté et peut rejouer
     * sans ressaisir son mot de passe.
     */
    public void afficherConnecte(Stage fenetre, KaptureAuth.Compte compteConnecte, String message) {
        fenetreActuelle = fenetre;
        compte = compteConnecte;
        reseau = null;
        champPseudo.setText(compte.identifiant());
        champPseudo.setDisable(true);
        champMotDePasse.setVisible(false);
        champMotDePasse.setManaged(false);
        boutonChangerCompte.setVisible(true);
        boutonChangerCompte.setManaged(true);
        boutonJouer.setDisable(false);
        boutonJouer.setText("REJOUER");
        labelMessage.setText(message + "\nConnecté en tant que " + compte.identifiant() + ".");
    }

    @FXML
    public void actionChangerCompte() {
        compte = null;
        champPseudo.clear();
        champPseudo.setDisable(false);
        champMotDePasse.clear();
        champMotDePasse.setVisible(true);
        champMotDePasse.setManaged(true);
        boutonChangerCompte.setVisible(false);
        boutonChangerCompte.setManaged(false);
        boutonJouer.setText("JOUER");
        labelMessage.setText("");
    }

    @FXML
    public void actionConnexion(ActionEvent event) {
        fenetreActuelle = (Stage) ((Node) event.getSource()).getScene().getWindow();
        if (compte != null) {
            // Déjà connecté (retour d'une partie) : on cherche directement un nouvel adversaire
            boutonJouer.setDisable(true);
            boutonChangerCompte.setDisable(true);
            chercherAdversaire(compte);
            return;
        }
        String identifiant = champPseudo.getText() == null ? "" : champPseudo.getText().trim();
        String motDePasse = champMotDePasse.getText() == null ? "" : champMotDePasse.getText();
        if (identifiant.isEmpty() || motDePasse.isEmpty()) {
            labelMessage.setText("Saisissez votre identifiant et votre mot de passe.");
            return;
        }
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
        reseau = null;
        if (compte != null && !champMotDePasse.isVisible()) {
            // déjà connecté : on garde le compte, le joueur peut réessayer
            labelMessage.setText(message);
            boutonJouer.setDisable(false);
            boutonJouer.setText("REJOUER");
            boutonChangerCompte.setDisable(false);
            return;
        }
        compte = null;
        labelMessage.setText(message);
        verrouiller(false, "JOUER");
    }

    private void verrouiller(boolean verrou, String texteBouton) {
        champPseudo.setDisable(verrou);
        champMotDePasse.setDisable(verrou);
        boutonJouer.setDisable(verrou);
        boutonJouer.setText(texteBouton);
    }

    public void transitionVersJeu(String couleurAttribuee, String pseudoAdversaire, String partieId,
                                  ReseauClient reseau) {
        if (fenetreActuelle == null) {
            // connexion automatique : la fenêtre n'a pas encore été obtenue par un clic
            fenetreActuelle = (Stage) boutonJouer.getScene().getWindow();
        }
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/kapture/jeu/game.fxml"));
            Parent root = loader.load();

            GameController gameController = loader.getController();
            reseau.setGameController(gameController);
            gameController.configurerPartieReseau(couleurAttribuee, compte.identifiant(), compte.joueurId(),
                    pseudoAdversaire, partieId, reseau);

            fenetreActuelle.setOnHidden(e -> gameController.fermer());
            KaptureAuth.Compte compteJoueur = compte;
            Stage fenetre = fenetreActuelle;
            gameController.setRetourAccueil(() -> revenirAccueil(fenetre, compteJoueur));
            fenetreActuelle.setTitle("Kapture - Échecs (" + compte.identifiant() + " - " + couleurAttribuee + ")");
            fenetreActuelle.setScene(new Scene(root));
            // La partie commence : on ramène la fenêtre devant (le joueur attendait peut-être ailleurs)
            com.kapture.jeu.Main.ramenerAuPremierPlan(fenetreActuelle);
        } catch (Exception e) {
            e.printStackTrace();
            echecConnexion("Impossible d'ouvrir la partie : " + e.getMessage());
        }
    }

    /** Recharge l'écran d'accueil dans la même fenêtre, avec le joueur toujours connecté. */
    private static void revenirAccueil(Stage fenetre, KaptureAuth.Compte compteJoueur) {
        try {
            FXMLLoader loader = new FXMLLoader(HubController.class.getResource("/com/kapture/jeu/hub.fxml"));
            Parent root = loader.load();
            HubController hub = loader.getController();
            hub.afficherConnecte(fenetre, compteJoueur, "Partie terminée.");
            fenetre.setOnHidden(null);
            fenetre.setTitle("Kapture - Accueil");
            fenetre.setScene(new Scene(root));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
