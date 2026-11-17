package com.thornes.kapture.web;

import com.thornes.kapture.dto.SdkDto;
import com.thornes.kapture.service.JeuService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Points d'entrée utilisés par le jeu (via le SDK Kapture). */
@RestController
@RequestMapping("/api/v1")
public class JeuController {

    private final JeuService service;

    public JeuController(JeuService service) {
        this.service = service;
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public SdkDto.SessionCreee demarrerSession(@RequestBody SdkDto.DemarrerSession demande) {
        return service.demarrerSession(demande);
    }

    @PostMapping("/sessions/{sessionId}/fin")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void terminerSession(@PathVariable("sessionId") String sessionId,
                                @RequestBody(required = false) SdkDto.FinSession demande) {
        service.terminerSession(sessionId, demande);
    }

    @GetMapping("/sessions/{sessionId}/bugs-actifs")
    public List<SdkDto.BugActif> bugsActifs(@PathVariable("sessionId") String sessionId) {
        return service.bugsActifs(sessionId);
    }

    @PostMapping("/evenements/lot")
    @ResponseStatus(HttpStatus.CREATED)
    public SdkDto.LotEnregistre enregistrerEvenements(@RequestBody SdkDto.LotEvenements lot) {
        return service.enregistrerEvenements(lot);
    }

    @PostMapping("/signalements")
    @ResponseStatus(HttpStatus.CREATED)
    public SdkDto.SignalementCree creerSignalement(@RequestBody SdkDto.NouveauSignalement demande) {
        return service.creerSignalement(demande);
    }
}
