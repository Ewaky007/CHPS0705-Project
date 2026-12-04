package com.thornes.kapture.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "JOUEUR")
public class Joueur {

    @Id
    @Column(length = 20)
    private String id;

    @Column(nullable = false, length = 50)
    private String pseudonyme;

    @Column(length = 50)
    private String nom;

    @Column(length = 50)
    private String prenom;

    private Integer age;

    @Column(length = 100)
    private String email;

    @Column(length = 34)
    private String iban;

    @Column(name = "cree_le")
    private LocalDateTime creeLe;

    protected Joueur() {
    }

    public Joueur(String id, String pseudonyme, String nom, String prenom, int age, String email, String iban) {
        this.id = id;
        this.pseudonyme = pseudonyme;
        this.nom = nom;
        this.prenom = prenom;
        this.age = age;
        this.email = email;
        this.iban = iban;
        this.creeLe = LocalDateTime.now();
    }

    public Joueur(String id, String pseudonyme) {
        this.id = id;
        this.pseudonyme = pseudonyme;
        this.creeLe = LocalDateTime.now();
    }

    public String getId() { return id; }
    public String getPseudonyme() { return pseudonyme; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public Integer getAge() { return age; }
    public String getEmail() { return email; }
    public String getIban() { return iban; }
    public LocalDateTime getCreeLe() { return creeLe; }
}
