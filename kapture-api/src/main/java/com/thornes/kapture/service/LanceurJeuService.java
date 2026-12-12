package com.thornes.kapture.service;

import java.io.File;
import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Lance le jeu JavaFX sur l'ordinateur qui fait tourner l'API, déjà connecté au compte du joueur.
 *
 * <p>Le navigateur ne peut pas démarrer un programme : c'est l'API qui le fait, à la demande du
 * joueur connecté sur le site. Le jeu reçoit un jeton à usage unique (variable KAPTURE_JETON),
 * valable 2 minutes, qu'il échange contre l'identité du joueur : aucun mot de passe ne circule.
 * Réservé à la démonstration locale : l'API et le joueur sont sur le même ordinateur.
 */
@Service
public class LanceurJeuService {

    private static final Duration VALIDITE_JETON = Duration.ofMinutes(2);

    /** Identité du joueur rattachée à un jeton de lancement. */
    public record Identite(String identifiant, String joueurId) {
    }

    private record Jeton(Identite identite, Instant expire) {
    }

    private final Map<String, Jeton> jetons = new ConcurrentHashMap<>();
    private final SecureRandom aleatoire = new SecureRandom();

    private final boolean actif;
    private final String dossierJeu;
    private final String commande;

    public LanceurJeuService(@Value("${kapture.lanceur.actif:true}") boolean actif,
                             @Value("${kapture.lanceur.dossier-jeu:../jeu}") String dossierJeu,
                             @Value("${kapture.lanceur.commande:mvn -q javafx:run}") String commande) {
        this.actif = actif;
        this.dossierJeu = dossierJeu;
        this.commande = commande;
    }

    /** Crée un jeton à usage unique pour ce joueur. */
    public String creerJeton(String identifiant, String joueurId) {
        Instant maintenant = Instant.now();
        jetons.values().removeIf(j -> j.expire().isBefore(maintenant));
        byte[] octets = new byte[32];
        aleatoire.nextBytes(octets);
        String jeton = Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
        jetons.put(jeton, new Jeton(new Identite(identifiant, joueurId), maintenant.plus(VALIDITE_JETON)));
        return jeton;
    }

    /** Échange un jeton contre l'identité du joueur ; le jeton ne peut servir qu'une fois. */
    public Optional<Identite> consommer(String jeton) {
        if (jeton == null || jeton.isBlank()) {
            return Optional.empty();
        }
        Jeton trouve = jetons.remove(jeton.trim());
        if (trouve == null || trouve.expire().isBefore(Instant.now())) {
            return Optional.empty();
        }
        return Optional.of(trouve.identite());
    }

    /** Démarre le jeu dans le dossier configuré ; sa sortie va dans jeu/target/lancement-jeu.log. */
    public void lancer(String jeton, String apiUrl) {
        if (!actif) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Le lancement automatique du jeu est désactivé sur ce serveur (kapture.lanceur.actif).");
        }
        File dossier = new File(dossierJeu).getAbsoluteFile().toPath().normalize().toFile();
        if (!new File(dossier, "pom.xml").isFile()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Dossier du jeu introuvable : " + dossier + ". Réglez KAPTURE_DOSSIER_JEU au démarrage de l'API.");
        }
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        List<String> ligne = windows ? List.of("cmd", "/c", commande) : List.of("sh", "-c", commande);
        ProcessBuilder processus = new ProcessBuilder(ligne).directory(dossier).redirectErrorStream(true);
        processus.environment().put("KAPTURE_JETON", jeton);
        processus.environment().put("KAPTURE_API_URL", apiUrl);
        File journal = new File(dossier, "target/lancement-jeu.log");
        journal.getParentFile().mkdirs();
        processus.redirectOutput(Redirect.appendTo(journal));
        try {
            processus.start();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Impossible de lancer le jeu (" + e.getMessage() + "). Vérifiez que Maven est installé.");
        }
    }
}
