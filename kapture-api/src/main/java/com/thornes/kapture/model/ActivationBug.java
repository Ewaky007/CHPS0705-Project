package com.thornes.kapture.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Activation d'un bug sur une session par un administrateur ({@code desactiveLe} null = encore actif). */
@Entity
@Table(name = "ACTIVATION_BUG")
public class ActivationBug {

    @Id
    @Column(length = 20)
    private String id;

    @Column(name = "bug_id", nullable = false, length = 20)
    private String bugId;

    @Column(name = "session_id", nullable = false, length = 20)
    private String sessionId;

    @Column(length = 100)
    private String admin;

    @Column(name = "active_le", nullable = false)
    private LocalDateTime activeLe;

    @Column(name = "desactive_le")
    private LocalDateTime desactiveLe;

    protected ActivationBug() {
    }

    public ActivationBug(String id, String bugId, String sessionId, String admin, LocalDateTime activeLe) {
        this.id = id;
        this.bugId = bugId;
        this.sessionId = sessionId;
        this.admin = admin;
        this.activeLe = activeLe;
    }

    public String getId() { return id; }
    public String getBugId() { return bugId; }
    public String getSessionId() { return sessionId; }
    public String getAdmin() { return admin; }
    public LocalDateTime getActiveLe() { return activeLe; }
    public LocalDateTime getDesactiveLe() { return desactiveLe; }
    public void setDesactiveLe(LocalDateTime desactiveLe) { this.desactiveLe = desactiveLe; }
    public boolean estActive() { return desactiveLe == null; }
}
