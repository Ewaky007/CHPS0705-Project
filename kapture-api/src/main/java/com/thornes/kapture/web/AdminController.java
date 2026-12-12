package com.thornes.kapture.web;

import com.thornes.kapture.dto.AdminDto;
import com.thornes.kapture.service.AdminService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Points d'entrée utilisés par l'interface d'administration. */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final AdminService service;

    public AdminController(AdminService service) {
        this.service = service;
    }

    @GetMapping("/scenarios")
    public List<AdminDto.Scenario> scenarios() {
        return service.scenarios();
    }

    @GetMapping("/sessions")
    public List<AdminDto.Session> sessions() {
        return service.sessions();
    }

    @GetMapping("/signalements")
    public List<AdminDto.Report> signalements() {
        return service.signalements();
    }

    @GetMapping("/signalements/{signalementId}")
    public AdminDto.ReportDetail signalement(@PathVariable("signalementId") String signalementId) {
        return service.signalement(signalementId);
    }

    @GetMapping("/journal")
    public List<AdminDto.Activity> journal() {
        return service.journal();
    }

    @PostMapping("/scenarios/{scenarioId}/activer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activer(@PathVariable("scenarioId") String scenarioId,
                        @RequestBody AdminDto.CommandeScenario commande, Authentication authentication) {
        service.activer(scenarioId, commande, authentication.getName());
    }

    /** Supprime un signalement. Réservé aux administrateurs. */
    @DeleteMapping("/signalements/{signalementId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable("signalementId") String signalementId) {
        service.supprimerSignalement(signalementId);
    }

    /** Classe un signalement (statut, qualification, note). Réservé aux administrateurs. */
    @PutMapping("/signalements/{signalementId}/qualification")
    public AdminDto.Report qualifier(@PathVariable("signalementId") String signalementId,
                                     @RequestBody AdminDto.Qualification qualification,
                                     Authentication authentication) {
        return service.qualifier(signalementId, qualification, authentication.getName());
    }

    @PostMapping("/scenarios/{scenarioId}/desactiver")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desactiver(@PathVariable("scenarioId") String scenarioId,
                           @RequestBody AdminDto.CommandeScenario commande) {
        service.desactiver(scenarioId, commande);
    }
}
