package com.kapture.sdk.buffer;

import com.kapture.sdk.model.Evenement;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * Mémoire des événements du jeu. Elle tient deux listes :
 * <ul>
 *   <li>l'historique : les {@value #TAILLE_HISTORIQUE} derniers événements, joints à chaque signalement ;</li>
 *   <li>la file d'attente : les événements pas encore envoyés à l'API.</li>
 * </ul>
 * Les méthodes sont synchronisées car le jeu et le fil d'envoi du SDK y accèdent en même temps.
 */
public class BufferEvenement {

    private static final int TAILLE_HISTORIQUE = 100;
    private static final int TAILLE_MAX_ATTENTE = 1000;

    private final LinkedList<Evenement> historique = new LinkedList<>();
    private final LinkedList<Evenement> enAttente = new LinkedList<>();

    public synchronized void ajouter(Evenement evenement) {
        if (historique.size() >= TAILLE_HISTORIQUE) {
            historique.removeFirst();
        }
        historique.addLast(evenement);

        if (enAttente.size() >= TAILLE_MAX_ATTENTE) {
            enAttente.removeFirst();
        }
        enAttente.addLast(evenement);
    }

    /** Les derniers événements (du plus ancien au plus récent), qu'ils aient été envoyés ou non. */
    public synchronized List<Evenement> getEvenements() {
        return new ArrayList<>(historique);
    }

    public synchronized int nombreEnAttente() {
        return enAttente.size();
    }

    /** Retire et renvoie tous les événements en attente d'envoi. */
    public synchronized List<Evenement> prendreEnAttente() {
        List<Evenement> lot = new ArrayList<>(enAttente);
        enAttente.clear();
        return lot;
    }

    /** Replace en tête de file un lot dont l'envoi a échoué, pour le retenter plus tard. */
    public synchronized void remettreEnAttente(List<Evenement> lot) {
        enAttente.addAll(0, lot);
        while (enAttente.size() > TAILLE_MAX_ATTENTE) {
            enAttente.removeFirst();
        }
    }

    public synchronized void vider() {
        historique.clear();
        enAttente.clear();
    }
}
