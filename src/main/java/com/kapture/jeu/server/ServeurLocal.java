package com.kapture.jeu.server;

import org.java_websocket.server.WebSocketServer;
import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;

public class ServeurLocal extends WebSocketServer {
    
    // File d'attente des joueurs
    private List<WebSocket> joueursEnAttente = new ArrayList<>();

    public ServeurLocal(int port) {
        super(new InetSocketAddress(port));
    }

    @Override
    public void onOpen(WebSocket connexion, ClientHandshake handshake) {
        joueursEnAttente.add(connexion);
        System.out.println("Nouveau joueur connecté. Total en attente : " + joueursEnAttente.size());
        
        // Dès qu'on a 2 joueurs, on lance la partie !
        if (joueursEnAttente.size() == 2) {
            WebSocket joueur1 = joueursEnAttente.get(0);
            WebSocket joueur2 = joueursEnAttente.get(1);
            
            // On envoie le feu vert avec attribution des couleurs
            joueur1.send("{\"action\": \"GAME_START\", \"couleur\": \"BLANC\"}");
            joueur2.send("{\"action\": \"GAME_START\", \"couleur\": \"NOIR\"}");
            
            joueursEnAttente.clear(); // On vide la salle pour les 2 suivants
        }
    }

    @Override
    public void onMessage(WebSocket connexion, String message) {
        // Mode relais simple : on renvoie les mouvements de pièces à tout le monde
        broadcast(message);
    }

    @Override
    public void onClose(WebSocket connexion, int code, String raison, boolean distant) {
        joueursEnAttente.remove(connexion);
    }

    @Override
    public void onError(WebSocket connexion, Exception ex) {
        ex.printStackTrace();
    }

    @Override
    public void onStart() {
        System.out.println("Serveur local démarré sur le port : " + getPort());
    }

    // Point d'entrée pour lancer le serveur
    public static void main(String[] args) {
        ServeurLocal serveur = new ServeurLocal(8080);
        serveur.start();
    }
}