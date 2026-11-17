package com.kapture.jeu.controller;

import com.kapture.jeu.KaptureConfig;
import com.kapture.jeu.engine.Board;
import com.kapture.jeu.engine.Piece;
import com.kapture.jeu.engine.PieceColor;
import com.kapture.jeu.engine.PieceType;
import com.kapture.sdk.KaptureSDK;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.util.Duration;
import javafx.scene.control.Alert;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Contrôleur JavaFX faisant le pont entre l'interface utilisateur (Vues) et le moteur logique (Board).
 * Il relie aussi la partie à l'API Kapture via le SDK : envoi des coups, signalements,
 * et application des bugs expérimentaux activés par un administrateur.
 */
public class GameController {

    @FXML private GridPane grillePlateau;
    @FXML private Label labelInfo;
    @FXML private Label labelTempsBlanc;
    @FXML private Label labelTempsNoir;

    private static final int TAILLE_PLATEAU = 8;
    private static final int TAILLE_CASE = 120;

    private Board plateau;
    
    // Coordonnées de la pièce actuellement sélectionnée par le joueur
    private Integer ligSel = null;
    private Integer colSel = null;

    private int tempsBlanc = 600; // Temps initial
    private int tempsNoir = 600;
    private Timeline chrono;

    // --- Liaison avec l'API Kapture ---
    private KaptureSDK kapture;
    /** Bugs expérimentaux connus au dernier tic d'horloge (pour détecter les changements). */
    private Set<String> bugsConnus = Set.of();
    /** Camp ayant joué le dernier coup (pour repérer un joueur qui rejoue grâce au bug "coup double"). */
    private PieceColor dernierCamp = null;
    /** Résultat de la partie pour le bêta-testeur ; null tant qu'elle n'est pas finie. */
    private Boolean victoire = null;

    /**
     * Méthode appelée automatiquement par JavaFX après le chargement du fichier FXML.
     */
    @FXML
    public void initialize() {
        plateau = new Board();

        // Ouverture de la session Kapture (sans bloquer le jeu si l'API est arrêtée)
        kapture = new KaptureSDK(KaptureConfig.apiUrl());
        kapture.startSession(KaptureConfig.joueurId(), KaptureConfig.JEU_ID);

        majAffichage();
        lancerChrono();
    }

    /**
     * Démarre une boucle qui décrémente l'horloge du joueur actif chaque seconde.
     */
    private void lancerChrono() {
        chrono = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            appliquerChangementsDeBugs();

            // Bug expérimental : l'horloge ne décompte plus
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

    /**
     * Compare les bugs expérimentaux actifs à ceux du tic précédent. En cas de changement,
     * l'échiquier est redessiné et chaque nouveau bug est tracé dans les événements.
     * Rien n'est affiché au joueur : c'est à lui de remarquer l'anomalie.
     */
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

    /**
     * Formate et affiche le temps restant dans le label correspondant.
     */
    private void majTemps(Label label, int totalSec) {
        int min = totalSec / 60;
        int sec = totalSec % 60;
        label.setText(String.format("%02d:%02d", min, sec));
    }

    /**
     * Reconstruit la grille JavaFX en fonction de l'état actuel de la matrice Board.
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

                // Insertion de la pièce si la case n'est pas vide
                // Bug expérimental : les reines sont présentes mais ne sont plus dessinées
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

                grillePlateau.add(casePlateau, col, lig);
            }
        }
    }

    /**
     * Gère la logique de sélection et de déplacement lors d'un clic
     */
    private void clicCase(int lig, int col) {
        if (ligSel == null && colSel == null) {
            // Premier clic : sélection de la pièce
            Piece pClic = plateau.getPiece(lig, col);
            if (pClic != null && pClic.getCouleur() == plateau.getJoueurActif()) {
                ligSel = lig;
                colSel = col;
            }
        } else {
            // Second clic : annulation ou tentative de déplacement
            if (ligSel == lig && colSel == col) {
                ligSel = null; // Annulation si clic sur la même case
                colSel = null;
            } else {
                PieceColor camp = plateau.getJoueurActif();
                Piece pieceJouee = plateau.getPiece(ligSel, colSel);
                boolean deplacementOk = plateau.deplacerPiece(ligSel, colSel, lig, col);
                if (deplacementOk) {
                    boolean coupBonus = envoyerCoup(camp, pieceJouee, ligSel, colSel, lig, col);
                    ligSel = null;
                    colSel = null;
                    
                    // DÉTECTION DE FIN DE PARTIE
                    if (plateau.estEchecEtMat(plateau.getJoueurActif())) {
                        chrono.pause(); // Arrêt du temps
                        
                        String vainqueur = (plateau.getJoueurActif() == PieceColor.BLANC) ? "NOIRS" : "BLANCS";

                        // Le bêta-testeur joue les Blancs : la partie est gagnée si les Noirs sont mat.
                        // La session reste ouverte jusqu'à la fermeture du jeu pour permettre un signalement.
                        victoire = (plateau.getJoueurActif() == PieceColor.NOIR);
                        kapture.trackEvent("ECHEC_ET_MAT", Map.of("vainqueur", vainqueur));
                        
                        Alert alert = new Alert(Alert.AlertType.INFORMATION);
                        alert.setTitle("Fin de partie");
                        alert.setHeaderText("Échec et Mat !");
                        alert.setContentText("Victoire des " + vainqueur + " !");
                        alert.showAndWait();
                        
                        grillePlateau.setDisable(true);
                    } else if (kapture.estBugActif(KaptureConfig.BUG_COUP_DOUBLE) && !coupBonus) {
                        // Bug expérimental : le trait ne change pas, le même joueur peut rejouer une fois
                        plateau.rendreLeTrait();
                    }
                    
                } else {
                    // Si le déplacement échoue, on tente de sélectionner la nouvelle case
                    Piece pClic = plateau.getPiece(lig, col);
                    if (pClic != null && pClic.getCouleur() == plateau.getJoueurActif()) {
                        ligSel = lig;
                        colSel = col;
                    } else {
                        ligSel = null;
                        colSel = null;
                    }
                }
            }
        }
        majAffichage(); // Rafraîchissement après chaque interaction
    }

    /**
     * Associe un caractère à chaque type et couleur de pièce.
     */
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

    /**
     * Envoie le coup joué à Kapture. Si le même camp joue deux fois de suite,
     * c'est que le joueur a profité du bug "coup double" : on le trace aussi.
     *
     * @return {@code true} si ce coup est un second coup consécutif du même camp
     */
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

    /**
     * Boîte de dialogue de signalement : envoie la description du joueur à l'API Kapture,
     * avec l'état de l'échiquier et l'historique des derniers événements.
     */
    @FXML
    public void actionSignaler() {
        chrono.pause(); // Suspension du chrono pendant le signalement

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

            // L'état de l'échiquier est ajouté à l'historique joint au signalement
            kapture.trackEvent("ETAT_PLATEAU", plateau.etatPourKapture());
            kapture.reportBug("ANOMALIE", desc).thenAccept(etat -> Platform.runLater(() ->
                    labelInfo.setText(switch (etat) {
                        case ENREGISTRE -> "Signalement envoyé !";
                        case EN_ATTENTE -> "Signalement gardé : il sera envoyé dès que le serveur répondra";
                        case REFUSE -> "Signalement refusé par le serveur";
                    })));
        });

        chrono.play(); // Reprise du jeu
    }

    /**
     * Appelée à la fermeture du jeu : termine la session Kapture et envoie les derniers événements.
     */
    public void fermer() {
        if (chrono != null) {
            chrono.stop();
        }
        if (kapture != null) {
            if (victoire != null) {
                kapture.endSession(victoire);
            }
            kapture.close(); // sans résultat connu, la session est close en "ABANDON"
        }
    }
}
