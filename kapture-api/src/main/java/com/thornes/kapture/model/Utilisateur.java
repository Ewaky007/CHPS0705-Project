package com.thornes.kapture.model;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class Utilisateur {

    @Id
    @Column(nullable = false, length = 100)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Convert(converter = RoleUtilisateurConverter.class)
    @Column(name = "`role`", nullable = false, length = 10)
    private RoleUtilisateur role = RoleUtilisateur.USER;

    @Column(name = "player_id", unique = true, length = 20)
    private String playerId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected Utilisateur() {
    }

    public Utilisateur(String username, String passwordHash, RoleUtilisateur role, String playerId) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.playerId = playerId;
        this.createdAt = LocalDateTime.now();
    }

    public Utilisateur(String username, String passwordHash, String playerId) {
        this(username, passwordHash, RoleUtilisateur.USER, playerId);
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public RoleUtilisateur getRole() {
        return role;
    }

    public String getPlayerId() {
        return playerId;
    }

    public void linkToPlayer(String playerId) {
        if (role != RoleUtilisateur.USER || this.playerId != null) {
            throw new IllegalStateException("Ce compte ne peut pas être associé à un autre profil joueur.");
        }
        this.playerId = playerId;
    }
}
