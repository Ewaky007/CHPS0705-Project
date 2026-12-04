package com.thornes.kapture.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public final class AuthDto {

    private AuthDto() {
    }

    public record Connexion(@NotBlank String username, @NotBlank String password) {
    }

    public record Utilisateur(String username, String role, boolean playerLinked, String playerId) {
    }

    public record CreationUtilisateur(
            @NotBlank @Size(max = 100) String username,
            @NotBlank @Size(min = 12) String password) {
    }

    public record CreationJoueur(
            @NotBlank @Size(max = 20) String playerId,
            @NotBlank @Email @Size(max = 100) String email,
            @NotBlank @Size(min = 12) String password) {
    }

    public record Etat(boolean configured) {
    }
}
