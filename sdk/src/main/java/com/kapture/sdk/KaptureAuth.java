package com.kapture.sdk;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * Connexion d'un bêta-testeur avec son compte Kapture (celui créé sur l'interface web).
 *
 * <pre>
 * KaptureAuth.Compte compte = KaptureAuth.connecter("http://localhost:8080", "alice", "motdepasse");
 * kapture.startSession(compte.joueurId(), "ECHECS");
 * </pre>
 */
public final class KaptureAuth {

    /** Compte joueur connecté : identifiant de connexion et identifiant joueur (ex. JOU-1A2B3C4D). */
    public record Compte(String identifiant, String joueurId) {
    }

    /** Échec de connexion, avec un message lisible par le joueur. */
    public static class EchecConnexion extends Exception {
        public EchecConnexion(String message) {
            super(message);
        }
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private KaptureAuth() {
    }

    /**
     * Connexion automatique d'un jeu lancé depuis le site : échange le jeton à usage unique reçu
     * au lancement (variable KAPTURE_JETON) contre l'identité du joueur. Appel bloquant.
     */
    public static Compte connecterParJeton(String apiUrl, String jeton) throws EchecConnexion {
        String base = apiUrl.endsWith("/") ? apiUrl.substring(0, apiUrl.length() - 1) : apiUrl;
        HttpClient client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        try {
            HttpResponse<String> reponse = client.send(HttpRequest.newBuilder()
                    .uri(URI.create(base + "/api/v1/auth/jeton-jeu"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(Map.of("jeton", jeton))))
                    .build(), HttpResponse.BodyHandlers.ofString());
            if (reponse.statusCode() == 401) {
                throw new EchecConnexion("Lien de lancement expiré : connectez-vous avec votre mot de passe.");
            }
            if (reponse.statusCode() != 200) {
                throw new EchecConnexion("Le serveur Kapture a refusé la connexion (" + reponse.statusCode() + ").");
            }
            JsonNode compte = MAPPER.readTree(reponse.body());
            String joueurId = compte.path("playerId").asText(null);
            if (joueurId == null || joueurId.isBlank()) {
                throw new EchecConnexion("Aucun profil joueur n'est lié à ce compte.");
            }
            return new Compte(compte.path("username").asText(""), joueurId);
        } catch (EchecConnexion e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EchecConnexion("Connexion interrompue.");
        } catch (Exception e) {
            throw new EchecConnexion("Serveur Kapture injoignable (" + base + "). Vérifiez que l'API est démarrée.");
        }
    }

    /**
     * Vérifie l'identifiant et le mot de passe auprès de l'API. Appel bloquant (quelques
     * secondes au plus) : à faire hors du fil de l'interface graphique.
     */
    public static Compte connecter(String apiUrl, String identifiant, String motDePasse) throws EchecConnexion {
        String base = apiUrl.endsWith("/") ? apiUrl.substring(0, apiUrl.length() - 1) : apiUrl;
        // Le gestionnaire de cookies garde le cookie XSRF-TOKEN entre les deux requêtes
        HttpClient client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .cookieHandler(new CookieManager())
                .build();
        try {
            // 1. Jeton anti-CSRF exigé par l'API pour la connexion
            HttpResponse<String> reponseJeton = client.send(HttpRequest.newBuilder()
                    .uri(URI.create(base + "/api/v1/auth/csrf"))
                    .timeout(Duration.ofSeconds(5))
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
            if (reponseJeton.statusCode() != 200) {
                throw new EchecConnexion("Le serveur Kapture a refusé la connexion (" + reponseJeton.statusCode() + ").");
            }
            String jeton = MAPPER.readTree(reponseJeton.body()).path("token").asText("");

            // 2. Connexion
            String corps = MAPPER.writeValueAsString(Map.of("username", identifiant, "password", motDePasse));
            HttpResponse<String> reponse = client.send(HttpRequest.newBuilder()
                    .uri(URI.create(base + "/api/v1/auth/login"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .header("X-XSRF-TOKEN", jeton)
                    .POST(HttpRequest.BodyPublishers.ofString(corps)).build(), HttpResponse.BodyHandlers.ofString());
            if (reponse.statusCode() == 401) {
                throw new EchecConnexion("Identifiant ou mot de passe incorrect.");
            }
            if (reponse.statusCode() != 200) {
                throw new EchecConnexion("Le serveur Kapture a refusé la connexion (" + reponse.statusCode() + ").");
            }

            JsonNode utilisateur = MAPPER.readTree(reponse.body());
            if ("ADMIN".equals(utilisateur.path("role").asText(""))) {
                throw new EchecConnexion("Ce compte est un compte administrateur : connectez-vous avec un compte joueur.");
            }
            String joueurId = utilisateur.path("playerId").asText(null);
            if (joueurId == null || joueurId.isBlank()) {
                throw new EchecConnexion("Aucun profil joueur n'est lié à ce compte.");
            }
            return new Compte(utilisateur.path("username").asText(identifiant), joueurId);
        } catch (EchecConnexion e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EchecConnexion("Connexion interrompue.");
        } catch (Exception e) {
            throw new EchecConnexion("Serveur Kapture injoignable (" + base + "). Vérifiez que l'API est démarrée.");
        }
    }
}
