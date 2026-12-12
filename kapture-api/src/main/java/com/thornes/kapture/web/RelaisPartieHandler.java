package com.thornes.kapture.web;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import com.thornes.kapture.service.Outils;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.ObjectMapper;

/**
 * Met en relation deux joueurs et relaie leurs coups.
 *
 * <p>Protocole (texte), inchangé par rapport à l'ancien ServeurLocal du jeu :
 * <ul>
 *   <li>client → serveur {@code JOIN:pseudo} : entrer dans la file d'attente ;</li>
 *   <li>serveur → clients {@code {"action":"GAME_START","couleur":"BLANC|NOIR","adversaire":"...","partie":"MAT-..."}}
 *       dès que deux joueurs attendent (le premier arrivé joue les Blancs). {@code partie} est commun
 *       aux deux joueurs : le jeu le transmet à l'API à l'ouverture de sa session, ce qui relie les
 *       deux sessions de la partie ;</li>
 *   <li>tout autre message (ex. {@code MOVE:6,4,4,4,false}) est transmis à l'adversaire, et à lui seul ;</li>
 *   <li>serveur → client {@code {"action":"OPPONENT_LEFT"}} si l'adversaire se déconnecte.</li>
 * </ul>
 */
@Component
public class RelaisPartieHandler extends TextWebSocketHandler {

    private static final String JOIN = "JOIN:";
    private static final int TAILLE_MAX_PSEUDO = 50;

    private final ObjectMapper json;

    // Accès protégés par "this" : les connexions arrivent sur plusieurs fils d'exécution.
    private final Map<String, WebSocketSession> connexions = new HashMap<>();
    private final Map<String, String> adversaires = new HashMap<>();
    private String enAttente;
    private String pseudoEnAttente;

    public RelaisPartieHandler(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        // Le décorateur rend l'envoi sûr même si deux fils écrivent en même temps sur la connexion.
        WebSocketSession protegee = new ConcurrentWebSocketSessionDecorator(session, 5000, 64 * 1024);
        synchronized (this) {
            connexions.put(session.getId(), protegee);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        String texte = message.getPayload();
        if (texte.startsWith(JOIN)) {
            rejoindre(session.getId(), texte.substring(JOIN.length()).trim());
            return;
        }
        WebSocketSession adversaire;
        synchronized (this) {
            adversaire = connexions.get(adversaires.get(session.getId()));
        }
        if (adversaire != null && adversaire.isOpen()) {
            adversaire.sendMessage(new TextMessage(texte));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws IOException {
        WebSocketSession adversaire = null;
        synchronized (this) {
            String id = session.getId();
            connexions.remove(id);
            if (id.equals(enAttente)) {
                enAttente = null;
                pseudoEnAttente = null;
            }
            String idAdversaire = adversaires.remove(id);
            if (idAdversaire != null) {
                adversaires.remove(idAdversaire);
                adversaire = connexions.get(idAdversaire);
            }
        }
        if (adversaire != null && adversaire.isOpen()) {
            adversaire.sendMessage(new TextMessage(enJson(Map.of("action", "OPPONENT_LEFT"))));
        }
    }

    /** Nombre de parties en cours (utile pour les tests et le suivi). */
    public synchronized int nombreParties() {
        return adversaires.size() / 2;
    }

    private void rejoindre(String id, String pseudo) throws IOException {
        String nom = pseudo.isEmpty() ? "Joueur" : pseudo.substring(0, Math.min(pseudo.length(), TAILLE_MAX_PSEUDO));
        WebSocketSession blanc;
        WebSocketSession noir;
        String pseudoBlanc;
        synchronized (this) {
            if (adversaires.containsKey(id) || id.equals(enAttente)) {
                return; // déjà en partie ou déjà en attente
            }
            WebSocketSession attente = enAttente == null ? null : connexions.get(enAttente);
            if (attente == null || !attente.isOpen()) {
                enAttente = id;
                pseudoEnAttente = nom;
                return;
            }
            blanc = attente;
            noir = connexions.get(id);
            pseudoBlanc = pseudoEnAttente;
            adversaires.put(blanc.getId(), id);
            adversaires.put(id, blanc.getId());
            enAttente = null;
            pseudoEnAttente = null;
        }
        String partie = Outils.nouvelId("MAT");
        blanc.sendMessage(new TextMessage(debutPartie("BLANC", nom, partie)));
        noir.sendMessage(new TextMessage(debutPartie("NOIR", pseudoBlanc, partie)));
    }

    private String debutPartie(String couleur, String adversaire, String partie) {
        Map<String, String> message = new LinkedHashMap<>();
        message.put("action", "GAME_START");
        message.put("couleur", couleur);
        message.put("adversaire", adversaire);
        message.put("partie", partie);
        return enJson(message);
    }

    private String enJson(Map<String, String> message) {
        return json.writeValueAsString(message);
    }
}
