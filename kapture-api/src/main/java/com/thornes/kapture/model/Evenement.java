package com.thornes.kapture.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "EVENEMENT")
public class Evenement {

    @Id
    @Column(length = 20)
    private String id;

    @Column(name = "partie_id", nullable = false, length = 20)
    private String partieId;

    @Column(name = "bug_id", length = 20)
    private String bugId;

    @Column(nullable = false, length = 30)
    private String type;

    @Column(nullable = false)
    private LocalDateTime horodatage;

    /** Données de l'événement, sérialisées en JSON. */
    @Column(name = "etat_jeu", columnDefinition = "TEXT")
    private String etatJeu;

    protected Evenement() {
    }

    public Evenement(String id, String partieId, String bugId, String type,
                     LocalDateTime horodatage, String etatJeu) {
        this.id = id;
        this.partieId = partieId;
        this.bugId = bugId;
        this.type = type;
        this.horodatage = horodatage;
        this.etatJeu = etatJeu;
    }

    public String getId() { return id; }
    public String getPartieId() { return partieId; }
    public String getBugId() { return bugId; }
    public String getType() { return type; }
    public LocalDateTime getHorodatage() { return horodatage; }
    public String getEtatJeu() { return etatJeu; }
}
