package com.thornes.kapture.config;

import com.thornes.kapture.web.RelaisPartieHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * Canal temps réel des parties à deux joueurs : ws://localhost:8080/ws/partie.
 * Il remplace l'ancien serveur séparé du module jeu (ServeurLocal, port 8081).
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    public static final String CHEMIN = "/ws/partie";

    private final RelaisPartieHandler relais;

    public WebSocketConfig(RelaisPartieHandler relais) {
        this.relais = relais;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // Le jeu JavaFX n'envoie pas d'en-tête Origin ; un navigateur d'un autre site serait refusé.
        registry.addHandler(relais, CHEMIN);
    }
}
