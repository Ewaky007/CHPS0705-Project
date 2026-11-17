package com.thornes.kapture.web;

import com.thornes.kapture.service.ApiException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Transforme les erreurs métier en réponse JSON : {"status": 404, "message": "..."}. */
@RestControllerAdvice
public class GestionErreurs {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> erreurMetier(ApiException erreur) {
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("status", erreur.getStatut().value());
        corps.put("message", erreur.getMessage());
        return ResponseEntity.status(erreur.getStatut()).body(corps);
    }
}
