package com.thornes.kapture.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Bug expérimental (= "scénario" côté interface d'administration).
 * Le champ {@code code} est l'identifiant technique que le jeu sait appliquer.
 */
@Entity
@Table(name = "BUG")
public class Bug {

    @Id
    @Column(length = 20)
    private String id;

    @Column(name = "jeu_id", nullable = false, length = 20)
    private String jeuId;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 20)
    private String type;

    @Column(nullable = false, length = 20)
    private String gravite;

    @Column(nullable = false)
    private boolean avantageux;

    protected Bug() {
    }

    public Bug(String id, String jeuId, String code, String nom, String description,
               String type, String gravite, boolean avantageux) {
        this.id = id;
        this.jeuId = jeuId;
        this.code = code;
        this.nom = nom;
        this.description = description;
        this.type = type;
        this.gravite = gravite;
        this.avantageux = avantageux;
    }

    public String getId() { return id; }
    public String getJeuId() { return jeuId; }
    public String getCode() { return code; }
    public String getNom() { return nom; }
    public String getDescription() { return description; }
    public String getType() { return type; }
    public String getGravite() { return gravite; }
    public boolean isAvantageux() { return avantageux; }
}
