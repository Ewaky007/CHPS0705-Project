package com.thornes.kapture.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Permet au frontend et au jeu de vérifier que l'API répond. */
@RestController
public class SanteController {

    @GetMapping("/api/v1/sante")
    public Map<String, String> sante() {
        return Map.of("statut", "OK");
    }
}
