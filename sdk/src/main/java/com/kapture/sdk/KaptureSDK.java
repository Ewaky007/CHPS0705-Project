package com.kapture.sdk;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kapture.sdk.buffer.BufferEvenement;
import com.kapture.sdk.model.Evenement;
import com.kapture.sdk.model.Signalement;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * SDK Kapture : relie un jeu à l'API REST Kapture.
 *
 * <pre>
 * KaptureSDK kapture = new KaptureSDK("http://localhost:8080");
 * kapture.startSession("JOU-001", "ECHECS");      // ouvre une session côté API
 * kapture.trackEvent("COUP", donnees);            // enregistre un événement de jeu
 * if (kapture.estBugActif("CHRONO_FIGE")) { ... } // bug expérimental activé par un administrateur ?
 * kapture.reportBug("ANOMALIE", "description");   // signalement du joueur (EtatSignalement en retour)
 * kapture.endSession(true);                       // fin de partie
 * kapture.close();                                // à la fermeture du jeu
 * </pre>
 *
 * Aucun appel ne bloque le jeu : les échanges réseau se font sur un fil d'exécution dédié.
 * Si l'API est injoignable, le jeu continue de fonctionner ; les événements et les signalements
 * sont gardés en mémoire et envoyés dès que l'API répond.
 */
public class KaptureSDK implements AutoCloseable {

    /** Nombre d'événements en attente qui déclenche un envoi immédiat. */
    private static final int TAILLE_LOT = 10;
    /** Fréquence de synchronisation avec l'API (envoi des événements, lecture des bugs actifs). */
    private static final long INTERVALLE_SYNCHRO_MS = 2000;

    private final String apiUrl;
    private final HttpClient httpClient;
    private final ObjectMapper mapper;
    private final BufferEvenement buffer;
    private final ScheduledExecutorService executeur;

    private volatile String sessionId;
    private volatile String joueurId;
    private volatile String jeuId;
    private volatile String partieId;
    private volatile String couleur;
    private volatile Set<String> bugsActifs = Set.of();
    private ScheduledFuture<?> synchronisation;
    /** Signalements pas encore reçus par l'API, envoyés dans l'ordre où le joueur les a faits. */
    private final ConcurrentLinkedQueue<SignalementEnAttente> signalementsEnAttente = new ConcurrentLinkedQueue<>();

    /** Ce qu'est devenu un signalement après le premier essai d'envoi. */
    public enum EtatSignalement {
        /** Enregistré dans la base Kapture. */
        ENREGISTRE,
        /** API injoignable : il sera renvoyé automatiquement. */
        EN_ATTENTE,
        /** Refusé par l'API (données invalides) : il ne sera pas renvoyé. */
        REFUSE
    }

    /** Signalement mémorisé au moment où le joueur l'a fait, avec l'historique de ce moment-là. */
    private static final class SignalementEnAttente {
        final String categorie;
        final String description;
        final long signaleLe = System.currentTimeMillis();
        final List<Evenement> historique;
        volatile EtatSignalement etat = EtatSignalement.EN_ATTENTE;

        SignalementEnAttente(String categorie, String description, List<Evenement> historique) {
            this.categorie = categorie;
            this.description = description;
            this.historique = historique;
        }
    }

    /** Vrai tant que l'API ne répond pas (évite de répéter le même message d'erreur). */
    private volatile boolean horsLigne;

    public KaptureSDK(String apiUrl) {
        this.apiUrl = apiUrl.endsWith("/") ? apiUrl.substring(0, apiUrl.length() - 1) : apiUrl;
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        this.mapper = new ObjectMapper();
        this.buffer = new BufferEvenement();
        this.executeur = Executors.newSingleThreadScheduledExecutor(tache -> {
            Thread fil = new Thread(tache, "kapture-sdk");
            fil.setDaemon(true);
            return fil;
        });
    }

    // ------------------------------------------------------------------ API publique

    /** Démarre une session pour ce joueur et ce jeu (tous deux doivent exister côté API). */
    public synchronized void startSession(String joueurId, String jeuId) {
        startSession(joueurId, jeuId, null, null);
    }

    /**
     * Démarre une session pour une partie à deux joueurs.
     *
     * @param partieId identifiant de partie commun aux deux joueurs (reçu du serveur de parties)
     * @param couleur  couleur jouée : BLANC ou NOIR
     */
    public synchronized void startSession(String joueurId, String jeuId, String partieId, String couleur) {
        this.partieId = partieId;
        this.couleur = couleur;
        this.joueurId = joueurId;
        this.jeuId = jeuId;
        this.sessionId = null;
        this.bugsActifs = Set.of();
        if (synchronisation != null) {
            synchronisation.cancel(false);
        }
        synchronisation = executeur.scheduleWithFixedDelay(
                this::synchroniser, 0, INTERVALLE_SYNCHRO_MS, TimeUnit.MILLISECONDS);
    }

    /** Enregistre un événement de jeu. {@code data} peut être une Map, une liste, un texte ou null. */
    public void trackEvent(String type, Object data) {
        buffer.ajouter(new Evenement(type, data));
        if (buffer.nombreEnAttente() >= TAILLE_LOT) {
            executeur.execute(this::envoyerEvenements);
        }
    }

    /** Vrai si un administrateur a activé ce bug expérimental sur la session en cours. */
    public boolean estBugActif(String code) {
        return bugsActifs.contains(code);
    }

    /** Codes des bugs expérimentaux actuellement actifs sur la session. */
    public Set<String> getBugsActifs() {
        return bugsActifs;
    }

    /** Identifiant de la session côté API, ou null tant que l'API n'a pas répondu. */
    public String getSessionId() {
        return sessionId;
    }

    /**
     * Signale un bug, accompagné de l'historique des événements récents.
     * Si l'API ne répond pas, le signalement est gardé et renvoyé automatiquement plus tard.
     *
     * @return l'état du signalement après le premier essai d'envoi
     */
    public CompletableFuture<EtatSignalement> reportBug(String categorie, String description) {
        SignalementEnAttente signalement = new SignalementEnAttente(categorie, description, buffer.getEvenements());
        signalementsEnAttente.add(signalement);
        if (executeur.isShutdown()) {
            return CompletableFuture.completedFuture(EtatSignalement.EN_ATTENTE);
        }
        return CompletableFuture.supplyAsync(() -> {
            envoyerSignalementsEnAttente();
            return signalement.etat;
        }, executeur);
    }

    /** Nombre de signalements faits par le joueur mais pas encore reçus par l'API. */
    public int nombreSignalementsEnAttente() {
        return signalementsEnAttente.size();
    }

    public void bugRemarque(String code, Map<String, ?> details) {
        trackEvent(TypesEvenement.BUG_REMARQUE, donneesBug(code, details));
    }

    public void bugExploite(String code, Map<String, ?> details) {
        trackEvent(TypesEvenement.BUG_EXPLOITE, donneesBug(code, details));
    }

    public void signalerAnomalie(String regle, Map<String, ?> details) {
        Map<String, Object> donnees = new LinkedHashMap<>();
        if (details != null) {
            donnees.putAll(details);
        }
        donnees.put(TypesEvenement.CLE_REGLE, regle);
        donnees.put("bugsActifs", List.copyOf(bugsActifs));
        trackEvent(TypesEvenement.INVARIANT_VIOLE, donnees);
    }

    private volatile boolean captureErreursActive;

    public synchronized void activerCaptureErreurs() {
        if (captureErreursActive) {
            return;
        }
        captureErreursActive = true;
        Thread.UncaughtExceptionHandler precedent = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((fil, erreur) -> {
            try {
                Map<String, Object> donnees = new LinkedHashMap<>();
                donnees.put(TypesEvenement.CLE_REGLE, erreur.getClass().getSimpleName());
                donnees.put("exception", erreur.getClass().getName());
                donnees.put("message", String.valueOf(erreur.getMessage()));
                donnees.put("fil", fil.getName());
                StackTraceElement[] pile = erreur.getStackTrace();
                if (pile.length > 0) {
                    donnees.put("origine", pile[0].toString());
                }
                donnees.put("bugsActifs", List.copyOf(bugsActifs));
                trackEvent(TypesEvenement.CRASH, donnees);
                if (!executeur.isShutdown()) {
                    executeur.execute(this::envoyerEvenements);
                }
            } catch (RuntimeException ignoree) {
            }
            if (precedent != null) {
                precedent.uncaughtException(fil, erreur);
            } else {
                erreur.printStackTrace();
            }
        });
    }

    private static Map<String, Object> donneesBug(String code, Map<String, ?> details) {
        Map<String, Object> donnees = new LinkedHashMap<>();
        if (details != null) {
            donnees.putAll(details);
        }
        donnees.put(TypesEvenement.CLE_BUG, code);
        return donnees;
    }

    /** Termine la session en cours sur un match nul (résultat « NUL », 0 point au classement). */
    public void endSessionNulle() {
        trackEvent("PARTIE_NULLE", null);
        terminer("NUL");
    }

    /** Termine la session en cours sur une victoire ou une défaite du joueur. */
    public void endSession(boolean victoire) {
        trackEvent(victoire ? TypesEvenement.PARTIE_GAGNEE : TypesEvenement.PARTIE_PERDUE, null);
        terminer(victoire ? "VICTOIRE" : "DEFAITE");
    }

    /**
     * À appeler à la fermeture du jeu : clôt la session si elle est encore ouverte (résultat
     * "ABANDON"), envoie les derniers événements et arrête le fil d'exécution du SDK.
     */
    @Override
    public void close() {
        terminer("ABANDON");
        executeur.shutdown();
        try {
            if (!executeur.awaitTermination(5, TimeUnit.SECONDS)) {
                executeur.shutdownNow();
            }
        } catch (InterruptedException e) {
            executeur.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------ fonctionnement interne

    /** Programme la clôture de la session sur le fil du SDK, après l'envoi des derniers événements. */
    private synchronized void terminer(String resultat) {
        if (joueurId == null) {
            return; // aucune session à terminer
        }
        if (synchronisation != null) {
            synchronisation.cancel(false);
            synchronisation = null;
        }
        if (executeur.isShutdown()) {
            return;
        }
        executeur.execute(() -> {
            if (assurerSession()) {
                envoyerEvenements();
                envoyerSignalementsEnAttente();
                envoyer("POST", "/api/v1/sessions/" + sessionId + "/fin", Map.of("resultat", resultat));
                System.out.println("[Kapture] Session terminée : " + sessionId + " (" + resultat + ")");
            }
            if (!signalementsEnAttente.isEmpty()) {
                System.err.println("[Kapture] " + signalementsEnAttente.size()
                        + " signalement(s) perdu(s) : l'API était injoignable à la fermeture du jeu");
                signalementsEnAttente.clear();
            }
            sessionId = null;
            joueurId = null;
            jeuId = null;
            bugsActifs = Set.of();
        });
    }

    // Les méthodes ci-dessous s'exécutent toutes sur le fil "kapture-sdk".

    /** Tâche périodique : ouvre la session si besoin, envoie les événements, relit les bugs actifs. */
    private void synchroniser() {
        try {
            if (assurerSession()) {
                envoyerEvenements();
                envoyerSignalementsEnAttente();
                rafraichirBugsActifs();
            }
        } catch (RuntimeException e) {
            // ne jamais laisser une erreur arrêter la tâche périodique
            System.err.println("[Kapture] Erreur de synchronisation : " + e.getMessage());
        }
    }

    /** Ouvre la session côté API si ce n'est pas déjà fait. Renvoie faux si l'API ne répond pas. */
    private boolean assurerSession() {
        if (sessionId != null) {
            return true;
        }
        if (joueurId == null || jeuId == null) {
            return false;
        }
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("joueurId", joueurId);
        corps.put("jeuId", jeuId);
        if (partieId != null) {
            corps.put("matchId", partieId);
        }
        if (couleur != null) {
            corps.put("couleur", couleur);
        }
        HttpResponse<String> reponse = envoyer("POST", "/api/v1/sessions", corps);
        if (reponse == null) {
            return false;
        }
        if (!succes(reponse)) {
            System.err.println("[Kapture] Session refusée par l'API (" + reponse.statusCode() + ") : " + reponse.body());
            return false;
        }
        try {
            sessionId = mapper.readTree(reponse.body()).path("sessionId").asText(null);
        } catch (Exception e) {
            System.err.println("[Kapture] Réponse illisible : " + e.getMessage());
        }
        if (sessionId != null) {
            System.out.println("[Kapture] Session démarrée : " + sessionId);
        }
        return sessionId != null;
    }

    private void envoyerEvenements() {
        if (sessionId == null) {
            return;
        }
        List<Evenement> lot = buffer.prendreEnAttente();
        if (lot.isEmpty()) {
            return;
        }
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("sessionId", sessionId);
        corps.put("events", lot);
        HttpResponse<String> reponse = envoyer("POST", "/api/v1/evenements/lot", corps);
        if (reponse == null) {
            buffer.remettreEnAttente(lot); // API injoignable : on réessaiera
        } else if (!succes(reponse)) {
            System.err.println("[Kapture] Événements refusés par l'API (" + reponse.statusCode() + ")");
        }
    }

    /**
     * Envoie les signalements en attente, du plus ancien au plus récent. S'arrête au premier
     * échec réseau : les suivants restent en file et seront retentés à la prochaine synchronisation.
     */
    private void envoyerSignalementsEnAttente() {
        if (signalementsEnAttente.isEmpty() || !assurerSession()) {
            return;
        }
        envoyerEvenements(); // l'API doit avoir les événements qui précèdent le signalement
        SignalementEnAttente suivant;
        while ((suivant = signalementsEnAttente.peek()) != null) {
            Map<String, Object> corps = new LinkedHashMap<>();
            corps.put("signalement", new Signalement(joueurId, sessionId,
                    suivant.categorie, suivant.description, suivant.signaleLe));
            corps.put("evenementsAvant", suivant.historique);
            HttpResponse<String> reponse = envoyer("POST", "/api/v1/signalements", corps);
            if (reponse == null) {
                return; // API injoignable : nouvel essai plus tard
            }
            if (reponse.statusCode() == 404) {
                sessionId = null; // session inconnue de l'API : une nouvelle sera ouverte, puis nouvel essai
                return;
            }
            signalementsEnAttente.poll();
            suivant.etat = succes(reponse) ? EtatSignalement.ENREGISTRE : EtatSignalement.REFUSE;
            if (succes(reponse)) {
                System.out.println("[Kapture] Signalement enregistré par l'API : " + reponse.body());
            } else {
                System.err.println("[Kapture] Signalement refusé par l'API (" + reponse.statusCode() + ") : "
                        + reponse.body());
            }
        }
    }

    private void rafraichirBugsActifs() {
        HttpResponse<String> reponse = envoyer("GET", "/api/v1/sessions/" + sessionId + "/bugs-actifs", null);
        if (reponse == null) {
            return; // on garde le dernier état connu
        }
        if (reponse.statusCode() == 404) {
            sessionId = null; // l'API ne connaît plus la session (base réinitialisée) : on en rouvrira une
            bugsActifs = Set.of();
            return;
        }
        if (!succes(reponse)) {
            return;
        }
        try {
            Set<String> codes = new HashSet<>();
            for (JsonNode bug : mapper.readTree(reponse.body())) {
                String code = bug.path("code").asText(null);
                if (code != null) {
                    codes.add(code);
                }
            }
            bugsActifs = Set.copyOf(codes);
        } catch (Exception e) {
            System.err.println("[Kapture] Réponse illisible : " + e.getMessage());
        }
    }

    private static boolean succes(HttpResponse<String> reponse) {
        return reponse != null && reponse.statusCode() >= 200 && reponse.statusCode() < 300;
    }

    /** Envoie une requête à l'API. Renvoie null si l'API est injoignable. */
    private HttpResponse<String> envoyer(String methode, String chemin, Object corps) {
        try {
            HttpRequest.Builder requete = HttpRequest.newBuilder()
                    .uri(URI.create(apiUrl + chemin))
                    .timeout(Duration.ofSeconds(5))
                    .header("Accept", "application/json");
            if (corps == null) {
                requete.method(methode, HttpRequest.BodyPublishers.noBody());
            } else {
                requete.header("Content-Type", "application/json")
                        .method(methode, HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(corps)));
            }
            HttpResponse<String> reponse = httpClient.send(requete.build(), HttpResponse.BodyHandlers.ofString());
            if (horsLigne) {
                horsLigne = false;
                System.out.println("[Kapture] API de nouveau joignable");
            }
            return reponse;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            if (!horsLigne) {
                horsLigne = true;
                System.err.println("[Kapture] API injoignable (" + apiUrl + ") : le jeu continue hors ligne");
            }
            return null;
        }
    }
}
