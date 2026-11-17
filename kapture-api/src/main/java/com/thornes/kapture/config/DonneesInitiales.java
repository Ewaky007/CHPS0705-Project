package com.thornes.kapture.config;

import com.thornes.kapture.model.Bug;
import com.thornes.kapture.model.Jeu;
import com.thornes.kapture.model.Joueur;
import com.thornes.kapture.repository.BugRepository;
import com.thornes.kapture.repository.JeuRepository;
import com.thornes.kapture.repository.JoueurRepository;
import com.thornes.kapture.service.Outils;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Au démarrage, ajoute les données de référence dont le jeu a besoin si elles manquent :
 * le jeu d'échecs, trois joueurs de test fictifs et les bugs expérimentaux que le jeu sait appliquer.
 * Les lignes déjà présentes dans la base ne sont jamais modifiées ni supprimées.
 */
@Component
public class DonneesInitiales implements CommandLineRunner {

    public static final String JEU_ECHECS = "ECHECS";

    private final JeuRepository jeux;
    private final JoueurRepository joueurs;
    private final BugRepository bugs;

    public DonneesInitiales(JeuRepository jeux, JoueurRepository joueurs, BugRepository bugs) {
        this.jeux = jeux;
        this.joueurs = joueurs;
        this.bugs = bugs;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!jeux.existsById(JEU_ECHECS)) {
            jeux.save(new Jeu(JEU_ECHECS, "Échecs Kapture"));
        }

        // Données fictives : aucune de ces personnes ni de ces IBAN n'existe.
        ajouterJoueur(new Joueur("JOU-001", "Joueur 001", "Test", "Alpha", 20,
                "joueur001@example.com", "FR7600000000000000000000001"));
        ajouterJoueur(new Joueur("JOU-002", "Joueur 002", "Test", "Bravo", 22,
                "joueur002@example.com", "FR7600000000000000000000002"));
        ajouterJoueur(new Joueur("JOU-003", "Joueur 003", "Test", "Charlie", 24,
                "joueur003@example.com", "FR7600000000000000000000003"));

        // Les codes doivent correspondre à ceux reconnus par le jeu (classe KaptureConfig du module jeu).
        ajouterBug("BUG-001", "CHRONO_FIGE", "Chrono figé",
                "L'horloge du joueur au trait ne décompte plus.",
                "Temps", "Modérée", true);
        ajouterBug("BUG-002", "COUP_DOUBLE", "Coup double",
                "Le trait ne change pas après un coup : chaque joueur peut jouer deux coups de suite.",
                "Règles", "Critique", true);
        ajouterBug("BUG-003", "REINES_INVISIBLES", "Reines invisibles",
                "Les reines restent sur l'échiquier mais ne sont plus affichées.",
                "Affichage", "Majeure", false);
    }

    private void ajouterJoueur(Joueur joueur) {
        if (!joueurs.existsById(joueur.getId())) {
            joueurs.save(joueur);
        }
    }

    /** Ajoute le bug s'il n'existe pas déjà pour ce jeu ; prend un autre identifiant si celui prévu est déjà pris. */
    private void ajouterBug(String idPrevu, String code, String nom, String description,
                            String type, String gravite, boolean avantageux) {
        if (bugs.findByJeuIdAndCode(JEU_ECHECS, code).isPresent()) {
            return;
        }
        String id = bugs.existsById(idPrevu) ? Outils.nouvelId("BUG") : idPrevu;
        bugs.save(new Bug(id, JEU_ECHECS, code, nom, description, type, gravite, avantageux));
    }
}
