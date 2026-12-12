package com.thornes.kapture.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Session de jeu d'un bêta-testeur (table {@code SESSION}). */
@Entity
@Table(name = "SESSION")
public class SessionJeu {

    @Id
    @Column(length = 20)
    private String id;

    @Column(name = "joueur_id", nullable = false, length = 20)
    private String joueurId;

    @Column(name = "jeu_id", nullable = false, length = 20)
    private String jeuId;

    @Column(nullable = false)
    private LocalDateTime debut;

    private LocalDateTime fin;

    /** Partie à deux joueurs : même valeur pour les sessions des deux adversaires (null si partie solo). */
    @Column(name = "match_id", length = 20)
    private String matchId;

    /** Couleur jouée dans cette session : BLANC ou NOIR (null si inconnue). */
    @Column(length = 10)
    private String couleur;

    protected SessionJeu() {
    }

    public SessionJeu(String id, String joueurId, String jeuId, LocalDateTime debut) {
        this.id = id;
        this.joueurId = joueurId;
        this.jeuId = jeuId;
        this.debut = debut;
    }

    public String getId() { return id; }
    public String getJoueurId() { return joueurId; }
    public String getJeuId() { return jeuId; }
    public LocalDateTime getDebut() { return debut; }
    public LocalDateTime getFin() { return fin; }
    public void setFin(LocalDateTime fin) { this.fin = fin; }
    public String getMatchId() { return matchId; }
    public void setMatchId(String matchId) { this.matchId = matchId; }
    public String getCouleur() { return couleur; }
    public void setCouleur(String couleur) { this.couleur = couleur; }
}
