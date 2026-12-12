package com.thornes.kapture.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "SIGNALEMENT")
public class Signalement {

    public static final String STATUT_A_QUALIFIER = "A_QUALIFIER";
    public static final String STATUT_EN_ANALYSE = "EN_ANALYSE";
    public static final String STATUT_QUALIFIE = "QUALIFIE";

    @Id
    @Column(length = 20)
    private String id;

    @Column(name = "joueur_id", nullable = false, length = 20)
    private String joueurId;

    @Column(name = "session_id", nullable = false, length = 20)
    private String sessionId;

    @Column(name = "bug_id", length = 20)
    private String bugId;

    @Column(length = 50)
    private String categorie;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 20)
    private String statut;

    @Column(length = 30)
    private String classification;

    /** Qualification choisie par l'administrateur (voir AdminService.QUALIFICATIONS). */
    @Column(length = 30)
    private String qualification;

    @Column(name = "note_admin", columnDefinition = "TEXT")
    private String noteAdmin;

    @Column(name = "qualifie_par", length = 100)
    private String qualifiePar;

    @Column(name = "qualifie_le")
    private LocalDateTime qualifieLe;

    @Column(name = "signale_le", nullable = false)
    private LocalDateTime signaleLe;

    /** Historique des événements précédant le signalement, sérialisé en JSON. */
    @Column(name = "evenements_avant", columnDefinition = "TEXT")
    private String evenementsAvant;

    protected Signalement() {
    }

    public Signalement(String id, String joueurId, String sessionId, String bugId, String categorie,
                       String description, LocalDateTime signaleLe, String evenementsAvant) {
        this.id = id;
        this.joueurId = joueurId;
        this.sessionId = sessionId;
        this.bugId = bugId;
        this.categorie = categorie;
        this.description = description;
        this.statut = STATUT_A_QUALIFIER;
        this.signaleLe = signaleLe;
        this.evenementsAvant = evenementsAvant;
    }

    public String getId() { return id; }
    public String getJoueurId() { return joueurId; }
    public String getSessionId() { return sessionId; }
    public String getBugId() { return bugId; }
    public String getCategorie() { return categorie; }
    public String getDescription() { return description; }
    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }
    public String getQualification() { return qualification; }
    public String getNoteAdmin() { return noteAdmin; }
    public String getQualifiePar() { return qualifiePar; }
    public LocalDateTime getQualifieLe() { return qualifieLe; }

    /** Enregistre le classement fait par un administrateur. */
    public void qualifier(String statut, String qualification, String note, String admin, LocalDateTime quand) {
        this.statut = statut;
        this.qualification = qualification;
        this.noteAdmin = note;
        this.qualifiePar = admin;
        this.qualifieLe = quand;
    }

    public String getClassification() { return classification; }
    public void setClassification(String classification) { this.classification = classification; }
    public LocalDateTime getSignaleLe() { return signaleLe; }
    public String getEvenementsAvant() { return evenementsAvant; }
}
