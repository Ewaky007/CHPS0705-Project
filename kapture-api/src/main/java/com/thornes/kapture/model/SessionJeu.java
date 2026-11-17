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
}
