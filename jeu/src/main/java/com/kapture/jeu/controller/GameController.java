package com.kapture.jeu.controller;

import com.kapture.jeu.KaptureConfig;
import com.kapture.jeu.engine.Board;
import com.kapture.jeu.engine.Piece;
import com.kapture.jeu.engine.PieceColor;
import com.kapture.jeu.engine.PieceType;
import com.kapture.jeu.network.ReseauClient;
import com.kapture.sdk.KaptureSDK;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.util.Duration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class GameController {

    @FXML private GridPane grillePlateau;
    @FXML private Label labelInfo;
    @FXML private Label labelTempsBlanc;
    @FXML private Label labelTempsNoir;

    private static final int TAILLE_PLATEAU = 8;
    private static final int TAILLE_CASE = 120;

    private Board plateau;

    private Integer ligSel = null;
    private Integer colSel = null;

    private int tempsBlanc = 600;
    private int tempsNoir = 600;
    private Timeline chrono;

    // --- Réseau 1v1 ---
    private PieceColor maCouleur = PieceColor.BLANC;
    private String monPseudo = "";
    private String pseudoAdversaire = "";
    private ReseauClient reseau;

    // --- Liaison avec l'API Kapture ---
    private KaptureSDK kapture;
    private Set<String> bugsConnus = Set.of();
    private PieceColor dernierCamp = null;
    private Boolean victoire = null;

    @FXML
    public void initialize() {
        plateau = new Board();
        kapture = new KaptureSDK(KaptureConfig.apiUrl());
    }

    /**
     * Appelée par le HubController juste après le chargement du FXML.
     */
    public void configurerPartieReseau(String couleurStr, String monPseudo, String pseudoAdversaire, ReseauClient reseau) {
        this.maCouleur = "NOIR".equals(couleurStr) ? PieceColor.NOIR : PieceColor.BLANC;
        this.monPseudo = monPseudo;
        this.pseudoAdversaire = pseudoAdversaire;
        this.reseau = reseau;

        // Démarre la session Kapture avec le pseudo tapé dans le Hub
        String idJoueur = (monPseudo != null && !monPseudo.isBlank()) ? monPseudo : KaptureConfig.joueurId();
        kapture.startSession(idJoueur, KaptureConfig.JEU_ID);

        majTexteInfo();
        majAffichage();
        lancerChrono();
    }

   private void majTexteInfo() {
        String trait = (plateau.getJoueurActif() == maCouleur) ? "À votre tour" : "Tour de " + pseudoAdversaire;
        labelInfo.setWrapText(true);
        labelInfo.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        labelInfo.setAlignment(javafx.geometry.Pos.CENTER);
        labelInfo.setText(monPseudo + " (" + maCouleur + ")\nvs " + pseudoAdversaire + "\n" + trait);
    }

    private void lancerChrono() {
        chrono = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            appliquerChangementsDeBugs();

            if (kapture.estBugActif(KaptureConfig.BUG_CHRONO_FIGE)) {
                return;
            }

            if (plateau.getJoueurActif() == PieceColor.BLANC) {
                tempsBlanc--;
                majTemps(labelTempsBlanc, tempsBlanc);
            } else {
                tempsNoir--;
                majTemps(labelTempsNoir, tempsNoir);
            }
        }));
        chrono.setCycleCount(Timeline.INDEFINITE);
        chrono.play();
    }

    private void appliquerChangementsDeBugs() {
        Set<String> actifs = kapture.getBugsActifs();
        if (actifs.equals(bugsConnus)) {
            return;
        }
        for (String code : actifs) {
            if (!bugsConnus.contains(code)) {
                kapture.trackEvent("BUG_APPLIQUE", Map.of("bug", code));
            }
        }
        bugsConnus = actifs;
        majAffichage();
    }

    private void majTemps(Label label, int totalSec) {
        int min = totalSec / 60;
        int sec = totalSec % 60;
        label.setText(String.format("%02d:%02d", min, sec));
    }

    /**
     * Reconstruit la grille en retournant l'échiquier à 180° si le joueur joue les NOIRS,
     * afin que chaque joueur ait toujours ses pions devant soi (en bas).
     */
    private void majAffichage() {
        grillePlateau.getChildren().clear();

        for (int lig = 0; lig < TAILLE_PLATEAU; lig++) {
            for (int col = 0; col < TAILLE_PLATEAU; col++) {
                StackPane casePlateau = new StackPane();
                casePlateau.setPrefSize(TAILLE_CASE, TAILLE_CASE);

                if (ligSel != null && ligSel == lig && colSel != null && colSel == col) {
                    casePlateau.setStyle("-fx-background-color: #7b61ff;");
                } else if ((lig + col) % 2 == 0) {
                    casePlateau.setStyle("-fx-background-color: #f0d9b5;");
                } else {
                    casePlateau.setStyle("-fx-background-color: #b58863;");
                }

                Piece p = plateau.getPiece(lig, col);
                boolean masquee = p != null && p.getType() == PieceType.REINE
                        && kapture.estBugActif(KaptureConfig.BUG_REINES_INVISIBLES);
                if (p != null && !masquee) {
                    Label labelPiece = new Label(getIconePiece(p));
                    labelPiece.setFont(Font.font(80));
                    casePlateau.getChildren().add(labelPiece);
                }

                final int l = lig;
                final int c = col;
                casePlateau.setOnMouseClicked(e -> clicCase(l, c));

                // Retournement visuel pour le joueur NOIR : ses pièces (lignes 0 et 1) passent en bas (lignes 7 et 6)
                int colAffichage = (maCouleur == PieceColor.NOIR) ? (TAILLE_PLATEAU - 1 - col) : col;
                int ligAffichage = (maCouleur == PieceColor.NOIR) ? (TAILLE_PLATEAU - 1 - lig) : lig;

                grillePlateau.add(casePlateau, colAffichage, ligAffichage);
            }
        }
    }

    private void clicCase(int lig, int col) {
        // Verrouillage : impossible de jouer si ce n'est pas le tour de notre couleur
        if (plateau.getJoueurActif() != maCouleur) {
            return;
        }

        if (ligSel == null && colSel == null) {
            Piece pClic = plateau.getPiece(lig, col);
            if (pClic != null && pClic.getCouleur() == maCouleur) {
                ligSel = lig;
                colSel = col;
            }
        } else {
            if (ligSel == lig && colSel == col) {
                ligSel = null;
                colSel = null;
            } else {
                PieceColor camp = plateau.getJoueurActif();
                Piece pieceJouee = plateau.getPiece(ligSel, colSel);
                int oldLig = ligSel;
                int oldCol = colSel;

                boolean deplacementOk = plateau.deplacerPiece(oldLig, oldCol, lig, col);
                if (deplacementOk) {
                    boolean coupBonus = envoyerCoup(camp, pieceJouee, oldLig, oldCol, lig, col);
                    ligSel = null;
                    colSel = null;

                    boolean garderTrait = false;
                    if (!plateau.estEchecEtMat(plateau.getJoueurActif())
                            && kapture.estBugActif(KaptureConfig.BUG_COUP_DOUBLE) && !coupBonus) {
                        plateau.rendreLeTrait();
                        garderTrait = true;
                    }

                    // Envoi du déplacement à l'adversaire via WebSocket
                    if (reseau != null) {
                        reseau.envoyerMessage("MOVE:" + oldLig + "," + oldCol + "," + lig + "," + col + "," + garderTrait);
                    }

                    majTexteInfo();
                    verifierFinDePartie();
                } else {
                    Piece pClic = plateau.getPiece(lig, col);
                    if (pClic != null && pClic.getCouleur() == maCouleur) {
                        ligSel = lig;
                        colSel = col;
                    } else {
                        ligSel = null;
                        colSel = null;
                    }
                }
            }
        }
        majAffichage();
    }

    /**
     * Applique le déplacement envoyé par l'adversaire sur le plateau local.
     */
    public void recevoirCoupAdverse(int ligDep, int colDep, int ligArr, int colArr, boolean garderTrait) {
        boolean ok = plateau.deplacerPiece(ligDep, colDep, ligArr, colArr);
        if (ok) {
            if (garderTrait) {
                plateau.rendreLeTrait();
            }
            ligSel = null;
            colSel = null;
            majTexteInfo();
            majAffichage();
            verifierFinDePartie();
        }
    }

    private void verifierFinDePartie() {
        if (plateau.estEchecEtMat(plateau.getJoueurActif())) {
            chrono.pause();

            PieceColor campGagnant = (plateau.getJoueurActif() == PieceColor.BLANC) ? PieceColor.NOIR : PieceColor.BLANC;
            String vainqueur = (campGagnant == PieceColor.BLANC) ? "BLANCS" : "NOIRS";

            victoire = (campGagnant == maCouleur);
            kapture.trackEvent("ECHEC_ET_MAT", Map.of("vainqueur", vainqueur));

            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Fin de partie");
            alert.setHeaderText("Échec et Mat !");
            alert.setContentText("Victoire des " + vainqueur + " !");
            alert.showAndWait();

            grillePlateau.setDisable(true);
        }
    }

    private String getIconePiece(Piece p) {
        return switch (p.getCouleur()) {
            case BLANC -> switch (p.getType()) {
                case ROI -> "♔"; case REINE -> "♕"; case TOUR -> "♖";
                case FOU -> "♗"; case CAVALIER -> "♘"; case PION -> "♙";
            };
            case NOIR -> switch (p.getType()) {
                case ROI -> "♚"; case REINE -> "♛"; case TOUR -> "♜";
                case FOU -> "♝"; case CAVALIER -> "♞"; case PION -> "♟";
            };
        };
    }

    private boolean envoyerCoup(PieceColor camp, Piece piece, int ligDep, int colDep, int ligArr, int colArr) {
        Map<String, Object> coup = new LinkedHashMap<>();
        coup.put("couleur", camp.name());
        coup.put("piece", piece.getType().name());
        coup.put("de", List.of(ligDep, colDep));
        coup.put("vers", List.of(ligArr, colArr));
        kapture.trackEvent("COUP", coup);

        boolean coupBonus = (camp == dernierCamp);
        if (coupBonus) {
            kapture.trackEvent("BUG_EXPLOITE", Map.of("bug", KaptureConfig.BUG_COUP_DOUBLE));
        }
        dernierCamp = camp;
        return coupBonus;
    }

    @FXML
    public void actionSignaler() {
        chrono.pause();

        Dialog<String> boite = new Dialog<>();
        boite.setTitle("Signaler une anomalie");
        boite.setHeaderText("Veuillez décrire le comportement anormal :");

        TextArea txtDesc = new TextArea();
        txtDesc.setPrefRowCount(4);
        txtDesc.setWrapText(true);

        VBox conteneur = new VBox(txtDesc);
        boite.getDialogPane().setContent(conteneur);
        boite.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        boite.setResultConverter(btn -> btn == ButtonType.OK ? txtDesc.getText() : null);

        Optional<String> res = boite.showAndWait();

        res.ifPresent(desc -> {
            labelInfo.setText("Envoi du signalement...");

            kapture.trackEvent("ETAT_PLATEAU", plateau.etatPourKapture());
            kapture.reportBug("ANOMALIE", desc).thenAccept(etat -> Platform.runLater(() ->
                    labelInfo.setText(switch (etat) {
                        case ENREGISTRE -> "Signalement envoyé !";
                        case EN_ATTENTE -> "Signalement gardé : il sera envoyé dès que le serveur répondra";
                        case REFUSE -> "Signalement refusé par le serveur";
                    })));
        });

        chrono.play();
    }

    public void fermer() {
        if (chrono != null) {
            chrono.stop();
        }
        if (kapture != null) {
            if (victoire != null) {
                kapture.endSession(victoire);
            }
            kapture.close();
        }
    }
}