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
    /** Vrai après fermer() : les événements de la connexion ne concernent plus l'interface. */
    private volatile boolean fermeVolontairement = false;

    public ReseauClient(String adresseServeur, HubController hubControleur, String monPseudo) {
        this.hubControleur = hubControleur;
        this.monPseudo = monPseudo;
        HttpClient.newHttpClient()
                .newWebSocketBuilder()
                .buildAsync(URI.create(adresseServeur), this)
                .thenAccept(ws -> this.webSocket = ws)
                .exceptionally(erreur -> {
                    Platform.runLater(() -> hubControleur.echecConnexion(
                            "Serveur de parties injoignable (" + adresseServeur + "). Vérifiez que l'API est démarrée."));
                    return null;
                });
    }

    public void setGameController(GameController gameController) {
        this.gameController = gameController;
    }

    public void envoyerMessage(String message) {
        if (webSocket != null) {
            webSocket.sendText(message, true);
        }
    }

    /** Ferme la connexion au serveur (fin de partie ou fermeture du jeu). */
    public void fermer() {
        fermeVolontairement = true;
        gameController = null;
        if (webSocket != null) {
            webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "fin");
        }
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        if (fermeVolontairement) {
            return null;
        }
        if (gameController != null) {
            Platform.runLater(gameController::adversaireParti);
        } else {
            Platform.runLater(() -> hubControleur.echecConnexion("Le serveur de parties a fermé la connexion."));
        }
        return null;
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        if (fermeVolontairement) {
            return;
        }
        if (gameController == null) {
            Platform.runLater(() -> hubControleur.echecConnexion("Connexion au serveur de parties perdue."));
        } else {
            Platform.runLater(gameController::adversaireParti);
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
            final String partie = messageRecu.contains("\"partie\":\"")
                    ? messageRecu.split("\"partie\":\"")[1].split("\"")[0] : null;
            Platform.runLater(() -> hubControleur.transitionVersJeu(couleur, advFinal, partie, this));
        } else if (messageRecu.contains("\"OPPONENT_LEFT\"") && gameController != null) {
            Platform.runLater(gameController::adversaireParti);
        } else if (messageRecu.startsWith("MOVE:") && gameController != null) {
            String[] parts = messageRecu.substring(5).split(",");
            int ligDep = Integer.parseInt(parts[0]);
            int colDep = Integer.parseInt(parts[1]);
            int ligArr = Integer.parseInt(parts[2]);
            int colArr = Integer.parseInt(parts[3]);
            boolean garderTrait = Boolean.parseBoolean(parts[4]);

            Platform.runLater(() -> gameController.recevoirCoupAdverse(ligDep, colDep, ligArr, colArr, garderTrait));
        } else if ("RESIGN".equals(messageRecu) && gameController != null) {
            Platform.runLater(gameController::recevoirAbandonAdverse);
        } else if ("DRAW_OFFER".equals(messageRecu) && gameController != null) {
            Platform.runLater(gameController::recevoirPropositionNul);
        } else if ("DRAW_ACCEPT".equals(messageRecu) && gameController != null) {
            Platform.runLater(gameController::recevoirNulAccepte);
        } else if ("DRAW_DECLINE".equals(messageRecu) && gameController != null) {
            Platform.runLater(gameController::recevoirNulRefuse);
        }

        webSocket.request(1);
        return null;
    }
}