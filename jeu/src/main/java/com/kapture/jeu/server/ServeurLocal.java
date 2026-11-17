package com.kapture.jeu.server;

import org.java_websocket.server.WebSocketServer;
import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;

public class ServeurLocal extends WebSocketServer {

    private final List<WebSocket> joueursEnAttente = new ArrayList<>();
    private final List<String> pseudosEnAttente = new ArrayList<>();

    public ServeurLocal(int port) {
        super(new InetSocketAddress(port));
    }

    @Override
    public void onOpen(WebSocket connexion, ClientHandshake handshake) {
        System.out.println("Connexion WebSocket ouverte, attente du pseudo...");
    }

    @Override
    public void onMessage(WebSocket connexion, String message) {
        if (message.startsWith("JOIN:")) {
            String pseudo = message.substring(5).trim();
            joueursEnAttente.add(connexion);
            pseudosEnAttente.add(pseudo);
            System.out.println("Testeur en attente : " + pseudo + " (" + joueursEnAttente.size() + "/2)");

            if (joueursEnAttente.size() >= 2) {
                WebSocket j1 = joueursEnAttente.get(0);
                String pseudo1 = pseudosEnAttente.get(0);
                WebSocket j2 = joueursEnAttente.get(1);
                String pseudo2 = pseudosEnAttente.get(1);

                j1.send("{\"action\":\"GAME_START\",\"couleur\":\"BLANC\",\"adversaire\":\"" + pseudo2 + "\"}");
                j2.send("{\"action\":\"GAME_START\",\"couleur\":\"NOIR\",\"adversaire\":\"" + pseudo1 + "\"}");

                joueursEnAttente.clear();
                pseudosEnAttente.clear();
            }
            return;
        }

        // Relais des déplacements uniquement à l'adversaire
        for (WebSocket client : getConnections()) {
            if (!client.equals(connexion)) {
                client.send(message);
            }
        }
    }

    @Override
    public void onClose(WebSocket connexion, int code, String raison, boolean distant) {
        int idx = joueursEnAttente.indexOf(connexion);
        if (idx != -1) {
            joueursEnAttente.remove(idx);
            pseudosEnAttente.remove(idx);
        }
    }

    @Override
    public void onError(WebSocket connexion, Exception ex) {
        ex.printStackTrace();
    }

    @Override
    public void onStart() {
        System.out.println("Serveur WebSocket démarré sur le port : " + getPort());
    }

    public static void main(String[] args) {
        new ServeurLocal(8081).start();
    }
}