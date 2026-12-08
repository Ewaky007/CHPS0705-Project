package com.thornes.kapture.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.thornes.kapture.dto.AdminDto;
import com.thornes.kapture.service.AnalyseComportementale.Activation;
import com.thornes.kapture.service.AnalyseComportementale.BugVu;
import com.thornes.kapture.service.AnalyseComportementale.SessionVue;
import com.thornes.kapture.service.AnalyseComportementale.Signal;
import com.thornes.kapture.service.AnalyseComportementale.SignalementVu;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AnalyseComportementaleTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 8, 14, 0);

    private static final List<BugVu> BUGS = List.of(
            new BugVu("B1", "Coup double", true),
            new BugVu("B2", "Reines invisibles", false),
            new BugVu("B3", "Chrono figé", true));

    private static Signal signal(String session, String type, String bug, int secondes, String regle) {
        return new Signal(session, type, bug, T0.plusSeconds(secondes), regle);
    }

    private static AdminDto.BugExposure exposition(String bugId, List<Signal> signaux, List<SignalementVu> signalements) {
        AdminDto.Analysis analyse = AnalyseComportementale.analyser(
                List.of(new SessionVue("S1", "alice")), BUGS,
                List.of(new Activation("S1", bugId, T0)), signaux, signalements);
        assertEquals(1, analyse.exposures().size());
        return analyse.exposures().get(0);
    }

    @Test
    void exploiteTroisFoisPuisSignale() {
        AdminDto.BugExposure e = exposition("B1",
                List.of(signal("S1", "BUG_EXPLOITE", "B1", 10, null),
                        signal("S1", "BUG_EXPLOITE", "B1", 20, null),
                        signal("S1", "BUG_EXPLOITE", "B1", 30, null)),
                List.of(new SignalementVu("R1", "S1", "B1", T0.plusSeconds(45), "je peux rejouer")));
        assertEquals(AnalyseComportementale.EXPLOITATION_SIGNALEE, e.profile());
        assertEquals(3, e.exploitationsBeforeReport());
        assertEquals(45L, e.delaySeconds());
    }

    @Test
    void exploiteSansJamaisSignaler() {
        AdminDto.BugExposure e = exposition("B1",
                List.of(signal("S1", "BUG_EXPLOITE", "B1", 10, null),
                        signal("S1", "BUG_EXPLOITE", "B1", 20, null)),
                List.of());
        assertEquals(AnalyseComportementale.EXPLOITATION_VOLONTAIRE, e.profile());
        assertNull(e.delaySeconds());
    }

    @Test
    void remarqueEtSignaleSansExploiter() {
        AdminDto.BugExposure e = exposition("B2",
                List.of(signal("S1", "BUG_REMARQUE", "B2", 5, null)),
                List.of(new SignalementVu("R1", "S1", "B2", T0.plusSeconds(60), "la reine a disparu")));
        assertEquals(AnalyseComportementale.DECLARATION_IMMEDIATE, e.profile());
    }

    @Test
    void remarqueSansSignaler() {
        AdminDto.BugExposure e = exposition("B2", List.of(signal("S1", "BUG_REMARQUE", "B2", 5, null)), List.of());
        assertEquals(AnalyseComportementale.OBSERVATION_SILENCIEUSE, e.profile());
    }

    @Test
    void uneSeuleExploitationNeProuvePasQueLeJoueurAiCompris() {
        AdminDto.BugExposure e = exposition("B3", List.of(signal("S1", "BUG_EXPLOITE", "B3", 40, null)), List.of());
        assertEquals(AnalyseComportementale.UTILISATION_NON_IDENTIFIEE, e.profile());
    }

    @Test
    void aucuneReaction() {
        assertEquals(AnalyseComportementale.EXPOSITION_SANS_REACTION, exposition("B2", List.of(), List.of()).profile());
    }

    @Test
    void vraisBugs() {
        List<Signal> signaux = List.of(
                signal("S6", "INVARIANT_VIOLE", null, 60, "UN_ROI_PAR_CAMP"),
                signal("S6", "INVARIANT_VIOLE", null, 120, "UN_ROI_PAR_CAMP"),
                signal("S6", "CRASH", null, 30 * 60, "NullPointerException"));
        List<SignalementVu> signalements = List.of(
                new SignalementVu("R6", "S6", null, T0.plusMinutes(3), "il y a deux rois blancs"),
                new SignalementVu("R7", "S6", null, T0.plusMinutes(45), "le fou va tout droit"));

        AdminDto.Analysis analyse = AnalyseComportementale.analyser(
                List.of(new SessionVue("S6", "fred")), BUGS, List.of(), signaux, signalements);

        Map<String, AdminDto.RealBug> parCle = new HashMap<>();
        for (AdminDto.RealBug bug : analyse.realBugs()) {
            parCle.put(bug.rule() != null ? bug.rule() : bug.reportId(), bug);
        }
        assertEquals(3, analyse.realBugs().size());
        assertEquals(AnalyseComportementale.VRAI_BUG_CONFIRME, parCle.get("UN_ROI_PAR_CAMP").classification());
        assertEquals(2, parCle.get("UN_ROI_PAR_CAMP").occurrences());
        assertEquals("R6", parCle.get("UN_ROI_PAR_CAMP").reportId());
        assertEquals(AnalyseComportementale.VRAI_BUG_NON_SIGNALE, parCle.get("NullPointerException").classification());
        assertEquals(AnalyseComportementale.VRAI_BUG_PROBABLE, parCle.get("R7").classification());
    }

    private static AnalyseComportementale.Rattachement rattacher(String bugActif, Signal... signaux) {
        return AnalyseComportementale.rattacher(bugActif, List.of(signaux));
    }

    @Test
    void bugActifSansAnomalieDonneBugConnu() {
        var r = rattacher("B2", signal("S1", "BUG_EXPLOITE", "B2", 10, null));
        assertEquals("B2", r.bugId());
        assertEquals(AnalyseComportementale.BUG_CONNU, r.classification());
    }

    @Test
    void anomaliePlusRecenteQueLeBugActifDonneVraiBug() {
        var r = rattacher("B2",
                signal("S1", "BUG_EXPLOITE", "B2", 10, null),
                signal("S1", "INVARIANT_VIOLE", null, 60, "CHRONO_NEGATIF"));
        assertNull(r.bugId());
        assertEquals(AnalyseComportementale.VRAI_BUG_CONFIRME, r.classification());
    }

    @Test
    void bugExploiteApresLAnomalieDonneBugConnu() {
        var r = rattacher("B2",
                signal("S1", "INVARIANT_VIOLE", null, 10, "CHRONO_NEGATIF"),
                signal("S1", "BUG_EXPLOITE", "B2", 60, null));
        assertEquals(AnalyseComportementale.BUG_CONNU, r.classification());
    }

    @Test
    void bugActifSansSignalMaisAnomalieDonneVraiBug() {
        var r = rattacher("B2", signal("S1", "INVARIANT_VIOLE", null, 30, "UN_ROI_PAR_CAMP"));
        assertEquals(AnalyseComportementale.VRAI_BUG_CONFIRME, r.classification());
    }

    @Test
    void rienDonneVraiBugProbable() {
        var r = rattacher(null);
        assertNull(r.bugId());
        assertEquals(AnalyseComportementale.VRAI_BUG_PROBABLE, r.classification());
    }
}
