package com.kapture.jeu.engine;

import com.kapture.jeu.engine.pieces.Cavalier;
import com.kapture.jeu.engine.pieces.Fou;
import com.kapture.jeu.engine.pieces.Pion;
import com.kapture.jeu.engine.pieces.Reine;
import com.kapture.jeu.engine.pieces.Roi;
import com.kapture.jeu.engine.pieces.Tour;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Moteur central du jeu d'échecs.
 * Gère la matrice représentant l'échiquier, l'alternance des tours de jeu,
 * la mémorisation de l'historique des coups et l'export de l'état de la partie
 * pour la plateforme Kapture.
 */
public class Board {
    private Piece[][] grille;
    private PieceColor joueurActif = PieceColor.BLANC;
    private List<String> historiqueCoups = new ArrayList<>();
    /** Case cible (ligne, colonne) où une prise en passant est possible au coup suivant, ou -1 si aucune. */
    private int enPassantLigne = -1;
    private int enPassantColonne = -1;

    public Board() {
        grille = new Piece[8][8];
        initialiserPlateau();
    }

    private void initialiserPlateau() {
        // --- NOIRS ---
        grille[0][0] = new Tour(PieceColor.NOIR);
        grille[0][1] = new Cavalier(PieceColor.NOIR);
        grille[0][2] = new Fou(PieceColor.NOIR);
        grille[0][3] = new Reine(PieceColor.NOIR);
        grille[0][4] = new Roi(PieceColor.NOIR);
        grille[0][5] = new Fou(PieceColor.NOIR);
        grille[0][6] = new Cavalier(PieceColor.NOIR);
        grille[0][7] = new Tour(PieceColor.NOIR);
        for (int i = 0; i < 8; i++) grille[1][i] = new Pion(PieceColor.NOIR);

        // --- BLANCS ---
        for (int i = 0; i < 8; i++) grille[6][i] = new Pion(PieceColor.BLANC);
        grille[7][0] = new Tour(PieceColor.BLANC);
        grille[7][1] = new Cavalier(PieceColor.BLANC);
        grille[7][2] = new Fou(PieceColor.BLANC);
        grille[7][3] = new Reine(PieceColor.BLANC);
        grille[7][4] = new Roi(PieceColor.BLANC);
        grille[7][5] = new Fou(PieceColor.BLANC);
        grille[7][6] = new Cavalier(PieceColor.BLANC);
        grille[7][7] = new Tour(PieceColor.BLANC);
    }

    public Piece getPiece(int ligne, int colonne) {
        return grille[ligne][colonne];
    }
    
    public PieceColor getJoueurActif() {
        return joueurActif;
    }

    /** Indique si la case donnée est actuellement la case cible d'une prise en passant. */
    public boolean estCaseEnPassant(int ligne, int colonne) {
        return ligne == enPassantLigne && colonne == enPassantColonne;
    }

    /**
     * Tente d'exécuter un mouvement sur le plateau.
     * Effectue une simulation pour garantir que le joueur ne met pas son propre Roi en échec.
     * 
     * @return {@code true} si le déplacement est légal, {@code false} s'il est rejeté.
     */
    public boolean deplacerPiece(int ligDep, int colDep, int ligArr, int colArr) {
        Piece pieceDep = grille[ligDep][colDep];
        Piece pieceArr = grille[ligArr][colArr];

        if (pieceDep == null || pieceDep.getCouleur() != joueurActif) return false;
        if (pieceArr != null && pieceArr.getCouleur() == joueurActif) return false;
        // Un Roi ne se capture jamais (cas possible seulement avec le bug expérimental "coup double")
        if (pieceArr != null && pieceArr.getType() == PieceType.ROI) return false;

        if (!pieceDep.estDeplacementValide(ligDep, colDep, ligArr, colArr, this)) {
            return false;
        }

        // --- SIMULATION DU DÉPLACEMENT ---
        boolean estPriseEnPassant = pieceDep.getType() == PieceType.PION
                && colDep != colArr
                && pieceArr == null
                && estCaseEnPassant(ligArr, colArr);
        Piece pionEnPassant = estPriseEnPassant ? grille[ligDep][colArr] : null;

        grille[ligArr][colArr] = pieceDep;
        grille[ligDep][colDep] = null;
        if (estPriseEnPassant) {
            grille[ligDep][colArr] = null;
        }
        
        // --- VÉRIFICATION DE LA SÉCURITÉ DU ROI ---
        if (estEnEchec(joueurActif)) {
            // Coup illégal : le Roi est en danger. On annule la simulation.
            grille[ligDep][colDep] = pieceDep;
            grille[ligArr][colArr] = pieceArr;
            if (estPriseEnPassant) {
                grille[ligDep][colArr] = pionEnPassant;
            }
            return false;
        }

        // Mise à jour de la cible en passant (valable uniquement pour le coup immédiatement suivant)
        if (pieceDep.getType() == PieceType.PION && Math.abs(ligArr - ligDep) == 2) {
            enPassantLigne = (ligDep + ligArr) / 2;
            enPassantColonne = colArr;
        } else {
            enPassantLigne = -1;
            enPassantColonne = -1;
        }

        // Promotion du Pion en Reine 
        if (pieceDep.getType() == PieceType.PION) {
            if (pieceDep.getCouleur() == PieceColor.BLANC && ligArr == 0) {
                grille[ligArr][colArr] = new Reine(PieceColor.BLANC);
            } else if (pieceDep.getCouleur() == PieceColor.NOIR && ligArr == 7) {
                grille[ligArr][colArr] = new Reine(PieceColor.NOIR);
            }
        }
        
        // Enregistrement dans l'historique
        String log = String.format("%s %s : [%d,%d] -> [%d,%d]%s",
                pieceDep.getCouleur().name(), pieceDep.getType().name(), ligDep, colDep, ligArr, colArr,
                estPriseEnPassant ? " (en passant)" : "");
        historiqueCoups.add(log);
        
        joueurActif = (joueurActif == PieceColor.BLANC) ? PieceColor.NOIR : PieceColor.BLANC;
        return true;
    }

    /**
    * Scanne le plateau pour savoir si le Roi de la couleur donnée est menacé.
    */
    private boolean estEnEchec(PieceColor couleurRoi) {
        int ligRoi = -1, colRoi = -1;

        // Trouver les coordonnées du Roi
        for (int l = 0; l < 8; l++) {
            for (int c = 0; c < 8; c++) {
                Piece p = grille[l][c];
                if (p != null && p.getType() == PieceType.ROI && p.getCouleur() == couleurRoi) {
                    ligRoi = l;
                    colRoi = c;
                    break;
                }
            }
        }

        if (ligRoi == -1) return false; // sécurité : pas de Roi trouvé

        // Vérifier si une pièce adverse possède une trajectoire valide vers ce Roi
        for (int l = 0; l < 8; l++) {
            for (int c = 0; c < 8; c++) {
                Piece attaquant = grille[l][c];
                if (attaquant != null && attaquant.getCouleur() != couleurRoi) {
                    // Délégation : on demande à la pièce ennemie si elle peut taper le Roi
                    if (attaquant.estDeplacementValide(l, c, ligRoi, colRoi, this)) {
                        return true; 
                    }
                }
            }
        }
        return false;
    }

    /**
     * Vérifie si le joueur de la couleur donnée est en Échec et Mat.
     */
    /** Échec et mat : le roi est en échec et aucun coup ne l'en sort. */
    public boolean estEchecEtMat(PieceColor couleur) {
        return estEnEchec(couleur) && !aUnCoupLegal(couleur);
    }

    /** Pat (match nul) : le roi n'est pas en échec, mais le camp au trait n'a aucun coup légal. */
    public boolean estPat(PieceColor couleur) {
        return !estEnEchec(couleur) && !aUnCoupLegal(couleur);
    }

    /** Vrai si ce camp a au moins un coup (prise en passant comprise) qui ne laisse pas son roi en échec. */
    private boolean aUnCoupLegal(PieceColor couleur) {
        for (int ligDep = 0; ligDep < 8; ligDep++) {
            for (int colDep = 0; colDep < 8; colDep++) {
                Piece piece = grille[ligDep][colDep];
                if (piece == null || piece.getCouleur() != couleur) {
                    continue;
                }
                for (int ligArr = 0; ligArr < 8; ligArr++) {
                    for (int colArr = 0; colArr < 8; colArr++) {
                        // Une case occupée par une pièce de son propre camp, ou par un roi, n'est pas jouable
                        Piece occupante = grille[ligArr][colArr];
                        if (occupante != null
                                && (occupante.getCouleur() == couleur || occupante.getType() == PieceType.ROI)) {
                            continue;
                        }
                        if (!piece.estDeplacementValide(ligDep, colDep, ligArr, colArr, this)) {
                            continue;
                        }
                        boolean estPriseEnPassant = piece.getType() == PieceType.PION
                                && colDep != colArr
                                && occupante == null
                                && estCaseEnPassant(ligArr, colArr);
                        Piece pionEnPassant = estPriseEnPassant ? grille[ligDep][colArr] : null;

                        // On joue le coup pour voir si le roi reste en échec, puis on le défait
                        grille[ligArr][colArr] = piece;
                        grille[ligDep][colDep] = null;
                        if (estPriseEnPassant) {
                            grille[ligDep][colArr] = null;
                        }
                        boolean toujoursEnEchec = estEnEchec(couleur);
                        grille[ligDep][colDep] = piece;
                        grille[ligArr][colArr] = occupante;
                        if (estPriseEnPassant) {
                            grille[ligDep][colArr] = pionEnPassant;
                        }
                        if (!toujoursEnEchec) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public int compter(PieceType type, PieceColor couleur) {
        int total = 0;
        for (Piece[] ligne : grille) {
            for (Piece p : ligne) {
                if (p != null && p.getType() == type && p.getCouleur() == couleur) {
                    total++;
                }
            }
        }
        return total;
    }

    public int nombrePieces() {
        int total = 0;
        for (Piece[] ligne : grille) {
            for (Piece p : ligne) {
                if (p != null) {
                    total++;
                }
            }
        }
        return total;
    }

    /**
     * Rend le trait au joueur qui vient de jouer (il pourra rejouer).
     * Utilisé uniquement par le bug expérimental "coup double" piloté depuis Kapture.
     */
    public void rendreLeTrait() {
        joueurActif = (joueurActif == PieceColor.BLANC) ? PieceColor.NOIR : PieceColor.BLANC;
    }

    /**
     * État complet de la partie (trait, historique des coups, pièces), sous une forme que le
     * SDK Kapture sait convertir en JSON. Joint aux signalements envoyés à l'API.
     */
    public Map<String, Object> etatPourKapture() {
        List<Map<String, Object>> pieces = new ArrayList<>();
        for (int lig = 0; lig < 8; lig++) {
            for (int col = 0; col < 8; col++) {
                Piece p = grille[lig][col];
                if (p != null) {
                    Map<String, Object> piece = new LinkedHashMap<>();
                    piece.put("type", p.getType().name());
                    piece.put("couleur", p.getCouleur().name());
                    piece.put("position", List.of(lig, col));
                    pieces.add(piece);
                }
            }
        }
        Map<String, Object> etat = new LinkedHashMap<>();
        etat.put("joueurActif", joueurActif.name());
        etat.put("historique", new ArrayList<>(historiqueCoups));
        etat.put("pieces", pieces);
        return etat;
    }
}
