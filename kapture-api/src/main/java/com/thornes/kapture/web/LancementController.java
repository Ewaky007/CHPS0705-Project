package com.thornes.kapture.web;

import com.thornes.kapture.service.ApiException;
import com.thornes.kapture.service.LanceurJeuService;
import com.thornes.kapture.service.PlayerProfileService;
import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Bouton « Lancer une partie » de l'espace joueur, et connexion automatique du jeu ainsi lancé. */
@RestController
public class LancementController {

    private final LanceurJeuService lanceur;
    private final PlayerProfileService profilsJoueur;

    public LancementController(LanceurJeuService lanceur, PlayerProfileService profilsJoueur) {
        this.lanceur = lanceur;
        this.profilsJoueur = profilsJoueur;
    }

    /** Lance le jeu sur cet ordinateur, connecté au compte du joueur, en attente d'un adversaire. */
    @PostMapping("/api/v1/joueur/lancer-jeu")
    public Map<String, String> lancer(Authentication authentication, HttpServletRequest requete) {
        if (authentication == null || authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Seul un compte joueur peut lancer une partie.");
        }
        if (!depuisCetOrdinateur(requete)) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Le lancement automatique ne fonctionne que sur l'ordinateur qui fait tourner l'API.");
        }
        String identifiant = authentication.getName();
        String joueurId = profilsJoueur.ensurePlayerProfile(identifiant);
        if (joueurId == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Aucun profil joueur n'est lié à ce compte.");
        }
        String jeton = lanceur.creerJeton(identifiant, joueurId);
        lanceur.lancer(jeton, "http://localhost:" + requete.getLocalPort());
        return Map.of("message", "Le jeu s'ouvre sur cet ordinateur, connecté en tant que " + identifiant + ".");
    }

    /** Le jeu lancé échange son jeton à usage unique contre l'identité du joueur. */
    @PostMapping("/api/v1/auth/jeton-jeu")
    public Map<String, String> jetonJeu(@RequestBody Map<String, String> corps) {
        LanceurJeuService.Identite identite = lanceur.consommer(corps == null ? null : corps.get("jeton"))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED,
                        "Jeton de lancement invalide ou expiré : relancez la partie depuis le site."));
        return Map.of("username", identite.identifiant(), "playerId", identite.joueurId());
    }

    private static boolean depuisCetOrdinateur(HttpServletRequest requete) {
        try {
            return InetAddress.getByName(requete.getRemoteAddr()).isLoopbackAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
