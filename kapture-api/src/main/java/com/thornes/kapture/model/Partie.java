package com.thornes.kapture.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "PARTIE")
public class Partie {

    @Id
    @Column(length = 20)
    private String id;

    @Column(name = "session_id", nullable = false, length = 20)
    private String sessionId;

    @Column(length = 10)
    private String resultat;

    @Column(nullable = false)
    private LocalDateTime debut;

    private LocalDateTime fin;

    protected Partie() {
    }

    public Partie(String id, String sessionId, LocalDateTime debut) {
        this.id = id;
        this.sessionId = sessionId;
        this.debut = debut;
    }

    public String getId() { return id; }
    public String getSessionId() { return sessionId; }
    public String getResultat() { return resultat; }
    public void setResultat(String resultat) { this.resultat = resultat; }
    public LocalDateTime getDebut() { return debut; }
    public LocalDateTime getFin() { return fin; }
    public void setFin(LocalDateTime fin) { this.fin = fin; }
}
