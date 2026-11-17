package com.kapture.jeu.network;

import com.kapture.jeu.controller.GameController;
import com.kapture.jeu.controller.HubController;
import javafx.application.Platform;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletionStage;

public class ReseauClient implements WebSocket.Listener {

    private WebSocket webSocket;
    private final HubController hubControleur;
    private final String monPseudo;
    private GameController gameController;

    public ReseauClient(String adresseServeur, HubController hubControleur, String monPseudo) {
        this.hubControleur = hubControleur;
        this.monPseudo = monPseudo;
        HttpClient.newHttpClient()
                .newWebSocketBuilder()
                .buildAsync(URI.create(adresseServeur), this)
                .thenAccept(ws -> this.webSocket = ws);
    }

    public void setGameController(GameController gameController) {
        this.gameController = gameController;
    }

    public void envoyerMessage(String message) {
        if (webSocket != null) {
            webSocket.sendText(message, true);
        }
    }

    @Override
    public void onOpen(WebSocket webSocket) {
        webSocket.sendText("JOIN:" + monPseudo, true);
        webSocket.request(1);
    }

    @Override
    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        String messageRecu = data.toString();

        if (messageRecu.contains("\"GAME_START\"")) {
            String couleur = messageRecu.contains("\"BLANC\"") ? "BLANC" : "NOIR";
            String adversaire = "Inconnu";
            if (messageRecu.contains("\"adversaire\":\"")) {
                adversaire = messageRecu.split("\"adversaire\":\"")[1].split("\"")[0];
            }
            final String advFinal = adversaire;
            Platform.runLater(() -> hubControleur.transitionVersJeu(couleur, advFinal, this));
        } else if (messageRecu.startsWith("MOVE:") && gameController != null) {
            String[] parts = messageRecu.substring(5).split(",");
            int ligDep = Integer.parseInt(parts[0]);
            int colDep = Integer.parseInt(parts[1]);
            int ligArr = Integer.parseInt(parts[2]);
            int colArr = Integer.parseInt(parts[3]);
            boolean garderTrait = Boolean.parseBoolean(parts[4]);

            Platform.runLater(() -> gameController.recevoirCoupAdverse(ligDep, colDep, ligArr, colArr, garderTrait));
        }

        webSocket.request(1);
        return null;
    }
}