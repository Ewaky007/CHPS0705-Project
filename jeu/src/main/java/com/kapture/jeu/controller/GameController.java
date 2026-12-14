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
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.util.Duration;

import java.util.HashSet;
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
    @FXML private Button boutonNul;
    @FXML private Button boutonAbandonner;

    private static final int TAILLE_PLATEAU = 8;
    private static final int TAILLE_CASE = 120;

    private Board plateau;

    private Integer ligSel = null;
    private Integer colSel = null;

    private int tempsBlanc = KaptureConfig.tempsPartieSecondes();
    private int tempsNoir = KaptureConfig.tempsPartieSecondes();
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

    /** Vrai si la partie s'est finie sur un match nul (pat ou nul accepté) : 0 point au classement. */
    private boolean nul = false;

    /** Vrai dès que la partie est finie (mat, temps écoulé, abandon, nul ou départ de l'adversaire). */
    private boolean terminee = false;
    private boolean propositionNulEnvoyee = false;
    /** Fourni par le Hub : ramène le joueur à l'accueil, toujours connecté. */
    private Runnable retourAccueil;

    private static final int SEUIL_CHRONO_FIGE_SEC = 15;
    private boolean coupBonusAccorde = false;
    private int secondesFigees = 0;
    private final Set<String> bugsRemarques = new HashSet<>();
    private final Set<String> anomaliesEnvoyees = new HashSet<>();

    @FXML
    public void initialize() {
        plateau = new Board();
        kapture = new KaptureSDK(KaptureConfig.apiUrl());
        kapture.activerCaptureErreurs();
    }

    /**
     * Appelée par le HubController juste après le chargement du FXML.
     */
    public void configurerPartieReseau(String couleurStr, String monPseudo, String joueurId,
                                       String pseudoAdversaire, String partieId, ReseauClient reseau) {
        this.maCouleur = "NOIR".equals(couleurStr) ? PieceColor.NOIR : PieceColor.BLANC;
        this.monPseudo = monPseudo;
        this.pseudoAdversaire = pseudoAdversaire;
        this.reseau = reseau;

        // Session Kapture ouverte au nom du compte joueur connecté dans le Hub
        // et reliée à celle de l'adversaire par l'identifiant de partie commun
        kapture.startSession(joueurId, KaptureConfig.JEU_ID, partieId, maCouleur.name());

        majTexteInfo();
        majTemps(labelTempsBlanc, tempsBlanc);
        majTemps(labelTempsNoir, tempsNoir);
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
                if (plateau.getJoueurActif() == maCouleur) {
                    secondesFigees++;
                }
                return;
            }

            if (plateau.getJoueurActif() == PieceColor.BLANC) {
                tempsBlanc--;
                majTemps(labelTempsBlanc, tempsBlanc);
            } else {
                tempsNoir--;
                majTemps(labelTempsNoir, tempsNoir);
            }
            verifierChrono();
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
        boolean negatif = totalSec < 0;
        int abs = Math.abs(totalSec);
        int min = abs / 60;
        int sec = abs % 60;
        label.setText(String.format("%s%02d:%02d", negatif ? "-" : "", min, sec));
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
                noterSelection(pClic);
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
                Piece pieceVisee = plateau.getPiece(lig, col);
                int piecesAvant = plateau.nombrePieces();
                int oldLig = ligSel;
                int oldCol = colSel;

                boolean deplacementOk = plateau.deplacerPiece(oldLig, oldCol, lig, col);
                if (deplacementOk) {
                    boolean coupBonus = envoyerCoup(camp, pieceJouee, oldLig, oldCol, lig, col);
                    noterCapture(pieceVisee);
                    noterExploitationChrono();
                    ligSel = null;
                    colSel = null;

                    boolean garderTrait = false;
                    if (!plateau.estEchecEtMat(plateau.getJoueurActif())
                            && kapture.estBugActif(KaptureConfig.BUG_COUP_DOUBLE) && !coupBonus) {
                        plateau.rendreLeTrait();
                        garderTrait = true;
                        coupBonusAccorde = true;
                    }
                    verifierInvariants(piecesAvant);

                    // Envoi du déplacement à l'adversaire via WebSocket
                    if (reseau != null) {
                        reseau.envoyerMessage("MOVE:" + oldLig + "," + oldCol + "," + lig + "," + col + "," + garderTrait);
                    }

                    majTexteInfo();
                    verifierFinDePartie();
                } else {
                    Piece pClic = plateau.getPiece(lig, col);
                    if (pClic != null && pClic.getCouleur() == maCouleur) {
                        noterSelection(pClic);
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
        PieceColor campAdverse = plateau.getJoueurActif();
        int piecesAvant = plateau.nombrePieces();
        boolean ok = plateau.deplacerPiece(ligDep, colDep, ligArr, colArr);
        if (ok) {
            dernierCamp = campAdverse;
            if (garderTrait) {
                plateau.rendreLeTrait();
            }
            verifierInvariants(piecesAvant);
            ligSel = null;
            colSel = null;
            majTexteInfo();
            majAffichage();
            verifierFinDePartie();
        }
    }

    /** Action à lancer pour revenir à l'accueil en fin de partie (fournie par le Hub). */
    public void setRetourAccueil(Runnable retourAccueil) {
        this.retourAccueil = retourAccueil;
    }

    /** L'adversaire s'est déconnecté : la partie s'arrête (la session sera close en « ABANDON »). */
    public void adversaireParti() {
        if (terminee) {
            return;
        }
        kapture.trackEvent("ADVERSAIRE_PARTI", Map.of("adversaire", pseudoAdversaire));
        // L'adversaire a quitté la partie : elle est gagnée (1 point au classement)
        victoire = true;
        terminerPartie("Victoire par abandon", pseudoAdversaire + " a quitté la partie : vous gagnez 1 point.");
    }

    private void verifierFinDePartie() {
        if (plateau.estEchecEtMat(plateau.getJoueurActif())) {
            PieceColor campGagnant = (plateau.getJoueurActif() == PieceColor.BLANC) ? PieceColor.NOIR : PieceColor.BLANC;
            String vainqueur = (campGagnant == PieceColor.BLANC) ? "BLANCS" : "NOIRS";

            victoire = (campGagnant == maCouleur);
            kapture.trackEvent("ECHEC_ET_MAT", Map.of("vainqueur", vainqueur));
            terminerPartie("Échec et Mat !", "Victoire des " + vainqueur + " !"
                    + (victoire ? " Vous gagnez 1 point." : ""));
        } else if (plateau.estPat(plateau.getJoueurActif())) {
            nul = true;
            kapture.trackEvent("PAT", Map.of("joueurBloque", plateau.getJoueurActif().name()));
            terminerPartie("Match nul", "Pat : le camp au trait n'a plus aucun coup possible. Aucun point.");
        }
    }

    /**
     * Fin de partie : arrête le jeu, propose de signaler une anomalie, puis ramène à l'accueil.
     * Le signalement éventuel est envoyé avant la clôture de la session Kapture.
     */
    private void terminerPartie(String titre, String message) {
        if (terminee) {
            return;
        }
        terminee = true;
        if (chrono != null) {
            chrono.pause();
        }
        grillePlateau.setDisable(true);
        if (boutonNul != null) {
            boutonNul.setDisable(true);
        }
        if (boutonAbandonner != null) {
            boutonAbandonner.setDisable(true);
        }
        labelInfo.setText(titre + "\n" + message);

        ButtonType signaler = new ButtonType("Signaler une anomalie");
        ButtonType accueil = new ButtonType("Retour à l'accueil");
        Alert alerte = new Alert(Alert.AlertType.INFORMATION);
        alerte.setTitle("Fin de partie");
        alerte.setHeaderText(titre);
        alerte.setContentText(message);
        alerte.getButtonTypes().setAll(signaler, accueil);
        Optional<ButtonType> choix = alerte.showAndWait();
        if (choix.isPresent() && choix.get() == signaler) {
            demanderSignalement();
        }
        revenirAccueil();
    }

    private void revenirAccueil() {
        fermer();
        if (retourAccueil != null) {
            retourAccueil.run();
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
            if (coupBonusAccorde) {
                kapture.bugExploite(KaptureConfig.BUG_COUP_DOUBLE, Map.of("piece", piece.getType().name()));
            } else {
                kapture.signalerAnomalie("TOUR_DOUBLE_NON_PREVU", Map.of("couleur", camp.name()));
            }
        }
        coupBonusAccorde = false;
        dernierCamp = camp;
        return coupBonus;
    }

    private void noterSelection(Piece piece) {
        if (piece.getType() == PieceType.REINE && kapture.estBugActif(KaptureConfig.BUG_REINES_INVISIBLES)) {
            remarquer(KaptureConfig.BUG_REINES_INVISIBLES, "SELECTION_REINE_INVISIBLE");
        }
    }

    private void noterCapture(Piece pieceCapturee) {
        if (pieceCapturee != null && pieceCapturee.getType() == PieceType.REINE
                && kapture.estBugActif(KaptureConfig.BUG_REINES_INVISIBLES)) {
            remarquer(KaptureConfig.BUG_REINES_INVISIBLES, "CAPTURE_REINE_INVISIBLE");
        }
    }

    private void noterExploitationChrono() {
        if (secondesFigees >= SEUIL_CHRONO_FIGE_SEC) {
            kapture.bugExploite(KaptureConfig.BUG_CHRONO_FIGE, Map.of("secondesGagnees", secondesFigees));
        }
        secondesFigees = 0;
    }

    private void remarquer(String code, String action) {
        if (bugsRemarques.add(code)) {
            kapture.bugRemarque(code, Map.of("action", action));
        }
    }

    private void verifierInvariants(int piecesAvant) {
        int roisBlancs = plateau.compter(PieceType.ROI, PieceColor.BLANC);
        int roisNoirs = plateau.compter(PieceType.ROI, PieceColor.NOIR);
        if (roisBlancs != 1 || roisNoirs != 1) {
            kapture.signalerAnomalie("UN_ROI_PAR_CAMP", Map.of("roisBlancs", roisBlancs, "roisNoirs", roisNoirs));
        }
        int pieces = plateau.nombrePieces();
        if (pieces > piecesAvant) {
            kapture.signalerAnomalie("PIECES_EN_PLUS", Map.of("avant", piecesAvant, "apres", pieces));
        } else if (piecesAvant - pieces > 1) {
            kapture.signalerAnomalie("PLUSIEURS_PIECES_PRISES", Map.of("avant", piecesAvant, "apres", pieces));
        }
    }

    private void verifierChrono() {
        if (KaptureConfig.bugChronoNegatifActif()) {
            if ((tempsBlanc < 0 || tempsNoir < 0) && anomaliesEnvoyees.add("CHRONO_NEGATIF")) {
                kapture.signalerAnomalie("CHRONO_NEGATIF", Map.of("tempsBlanc", tempsBlanc, "tempsNoir", tempsNoir));
            }
            return;
        }
        if (tempsBlanc <= 0 || tempsNoir <= 0) {
            chrono.pause();
            PieceColor campGagnant = (tempsBlanc <= 0) ? PieceColor.NOIR : PieceColor.BLANC;
            String vainqueur = (campGagnant == PieceColor.BLANC) ? "BLANCS" : "NOIRS";
            victoire = (campGagnant == maCouleur);
            kapture.trackEvent("TEMPS_ECOULE", Map.of("vainqueur", vainqueur));
            // Platform.runLater évite IllegalStateException sur showAndWait() depuis un KeyFrame Timeline
            Platform.runLater(() -> terminerPartie("Temps écoulé !", "Victoire des " + vainqueur + " au temps !"));
        }
    }

    @FXML
    public void actionSignaler() {
        chrono.pause();
        demanderSignalement();
        if (!terminee) {
            chrono.play(); // Reprise du jeu
        }
    }

    @FXML
    public void actionAbandonner() {
        if (terminee) {
            return;
        }
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Abandonner la partie");
        confirmation.setHeaderText("Confirmer l'abandon");
        confirmation.setContentText("Voulez-vous vraiment abandonner la partie ?");
        ButtonType oui = new ButtonType("Abandonner");
        ButtonType non = ButtonType.CANCEL;
        confirmation.getButtonTypes().setAll(oui, non);

        Optional<ButtonType> choix = confirmation.showAndWait();
        if (terminee || choix.isEmpty() || choix.get() != oui) {
            return;
        }
        if (reseau != null) {
            reseau.envoyerMessage("RESIGN");
        }
        kapture.trackEvent("ABANDON", Map.of("camp", maCouleur.name()));
        terminerPartie("Abandon", "Vous avez abandonné la partie.");
    }

    public void recevoirAbandonAdverse() {
        if (terminee) {
            return;
        }
        victoire = true;
        kapture.trackEvent("ABANDON_ADVERSE", Map.of("adversaire", pseudoAdversaire));
        terminerPartie("Victoire par abandon !", pseudoAdversaire + " a abandonné la partie : vous gagnez 1 point.");
    }

    @FXML
    public void actionProposerNul() {
        if (terminee || propositionNulEnvoyee) {
            return;
        }
        propositionNulEnvoyee = true;
        if (boutonNul != null) {
            boutonNul.setDisable(true);
            boutonNul.setText("Nul proposé...");
        }
        if (reseau != null) {
            reseau.envoyerMessage("DRAW_OFFER");
        }
        kapture.trackEvent("PROPOSITION_NUL", Map.of("camp", maCouleur.name()));
        labelInfo.setText(monPseudo + " (" + maCouleur + ")\nvs " + pseudoAdversaire + "\nMatch nul proposé...");
    }

    public void recevoirPropositionNul() {
        if (terminee) {
            return;
        }
        Alert demande = new Alert(Alert.AlertType.CONFIRMATION);
        demande.setTitle("Proposition de match nul");
        demande.setHeaderText(pseudoAdversaire + " propose un match nul");
        demande.setContentText("Acceptez-vous de terminer la partie par un match nul ?");
        ButtonType accepter = new ButtonType("Accepter");
        ButtonType refuser = new ButtonType("Refuser");
        demande.getButtonTypes().setAll(accepter, refuser);

        Optional<ButtonType> choix = demande.showAndWait();
        if (terminee) {
            return;
        }
        if (choix.isPresent() && choix.get() == accepter) {
            if (reseau != null) {
                reseau.envoyerMessage("DRAW_ACCEPT");
            }
            nul = true;
            kapture.trackEvent("MATCH_NUL", Map.of("adversaire", pseudoAdversaire));
            terminerPartie("Match nul !", "La partie se termine par un match nul. Aucun point.");
        } else {
            if (reseau != null) {
                reseau.envoyerMessage("DRAW_DECLINE");
            }
        }
    }

    public void recevoirNulAccepte() {
        if (terminee) {
            return;
        }
        nul = true;
        kapture.trackEvent("MATCH_NUL", Map.of("adversaire", pseudoAdversaire));
        terminerPartie("Match nul !", pseudoAdversaire + " a accepté le match nul. Aucun point.");
    }

    public void recevoirNulRefuse() {
        if (terminee) {
            return;
        }
        propositionNulEnvoyee = false;
        if (boutonNul != null) {
            boutonNul.setDisable(false);
            boutonNul.setText("Match nul");
        }
        majTexteInfo();
        labelInfo.setText(labelInfo.getText() + "\n(Match nul refusé)");
    }

    /** Boîte de dialogue de signalement : la description du joueur part vers l'API avec l'état du plateau. */
    private void demanderSignalement() {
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
    }

    /** Termine la session Kapture et la connexion à l'adversaire. Sans effet si déjà appelée. */
    public void fermer() {
        if (chrono != null) {
            chrono.stop();
        }
        if (reseau != null) {
            reseau.fermer();
            reseau = null;
        }
        if (kapture != null) {
            KaptureSDK sdk = kapture;
            Boolean resultat = victoire;
            boolean partieNulle = nul;
            kapture = null;
            // Envoi des derniers événements et clôture hors du fil graphique (jusqu'à quelques secondes)
            Thread cloture = new Thread(() -> {
                if (partieNulle) {
                    sdk.endSessionNulle();
                } else if (resultat != null) {
                    sdk.endSession(resultat);
                }
                sdk.close();
            }, "kapture-cloture");
            cloture.start();
        }
    }
}