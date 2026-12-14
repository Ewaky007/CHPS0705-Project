# Kapture — CHPS0705

Plateforme d'expérimentation : un administrateur active des **bugs contrôlés** dans un jeu
pendant qu'un bêta-testeur joue, puis observe si le joueur les remarque, les utilise et les signale.

Ce dossier réunit les quatre parties du projet, toutes reliées par l'API REST.

```text
kapture/
├── docker-compose.yml   Base MySQL (un seul conteneur)
├── database/            Schéma SQL (init.sql) et migrations de base
├── kapture-api/         API REST — Spring Boot, Java 21          → http://localhost:8080
├── sdk/                 SDK Java que le jeu utilise pour parler à l'API
├── jeu/                 Jeu d'échecs du bêta-testeur — JavaFX
└── frontend/            Interface web (admin + accès joueur) — React + Vite → http://localhost:5173
```

```text
 Jeu joueur A ─┐  REST /api/v1 (SDK)       ┌──────────────────┐
 Jeu joueur B ─┤  WebSocket /ws/partie ───►│  API kapture-api │──► MySQL
               │                           │  (port 8080)     │
 Frontend ─────┘  REST /api/v1 (admin)     └──────────────────┘
```

Le jeu et le frontend ne se parlent jamais directement et n'accèdent jamais à la base :
tout passe par l'API, qui est l'unique serveur à lancer.

- **REST `/api/v1`** : connexion des comptes, sessions de jeu, événements, signalements,
  pilotage des bugs et analyse.
- **WebSocket `/ws/partie`** : mise en relation de deux joueurs et transmission de leurs coups
  (il remplace l'ancien serveur séparé `ServeurLocal` sur le port 8081).

## Prérequis

| Outil | Version | Pour |
| --- | --- | --- |
| JDK | 21 ou plus | API, SDK, jeu |
| Maven | 3.9 ou plus | API, SDK, jeu |
| Node.js + npm | LTS | frontend |
| Docker Desktop | — | base MySQL (facultatif, voir « Sans Docker ») |

## Démarrage

Ouvrir quatre terminaux à la racine du projet, dans cet ordre.

**1. Base de données**

```bash
docker compose up -d
```

**2. API** — attendre le message `Started KaptureApplication`

```bash
cd kapture-api
```

Au premier démarrage, créer le compte administrateur avec des variables d'environnement
(identifiant et mot de passe de 12 caractères minimum). Le mot de passe est enregistré haché
dans la base. Il n'y a pas d'inscription administrateur publique. Dans PowerShell :

```powershell
$env:KAPTURE_ADMIN_USERNAME = "votre-identifiant"
$env:KAPTURE_ADMIN_PASSWORD = Read-Host "Mot de passe administrateur (12 caractères minimum)"
.\mvnw.cmd spring-boot:run
```

Au démarrage, l'API ajoute les données de référence si elles manquent : le jeu `ECHECS`,
trois joueurs de test fictifs (`JOU-001` à `JOU-003`) et trois bugs expérimentaux.
Un utilisateur peut créer un compte sur `/inscription`; son rôle est `user` par défaut.
Un profil joueur de jeu est créé et lié automatiquement, sans inventer d'informations personnelles.
Le compte initial est créé uniquement si la base ne contient encore aucun administrateur ;
changer les variables d'environnement ensuite ne réinitialise pas son mot de passe. Les routes
`/api/v1/admin/**` sont accessibles seulement après connexion. Les comptes sont stockés dans
`users` avec le rôle `admin` ou `user` (`user` par défaut).

**3. Frontend** — ouvrir ensuite http://localhost:5173

```bash
cd frontend
npm install        # la première fois seulement
npm run dev
```

**4. Jeu**

```bash
cd sdk && mvn install      # la première fois, et après chaque modification du SDK
cd ../jeu && mvn javafx:run
```

Le jeu demande l'**identifiant et le mot de passe d'un compte joueur** : celui créé sur
http://localhost:5173/inscription. Il vérifie le compte auprès de l'API, puis attend un
adversaire. Une partie se joue à deux : lancez le jeu deux fois (deux terminaux, ou deux
ordinateurs) avec deux comptes différents. Le premier connecté joue les Blancs.

**Plus simple : depuis le site.** Un joueur connecté sur http://localhost:5173 clique
**Lancer une partie** (onglet **Jouer** de son espace) : l'API ouvre la fenêtre du jeu sur cet
ordinateur, déjà connectée à son compte, en attente d'un adversaire. Aucun mot de passe à
retaper : le jeu reçoit un jeton à usage unique valable 2 minutes. Conditions :

- le navigateur, l'API et le jeu sont sur le **même ordinateur** (démonstration locale) ;
- le SDK est installé (`cd sdk && mvn install`) ;
- l'API a été lancée depuis `kapture-api` (sinon, indiquer le dossier du jeu avec
  `KAPTURE_DOSSIER_JEU`). `KAPTURE_LANCEUR_ACTIF=false` désactive le bouton.

La sortie du jeu ainsi lancé est écrite dans `jeu/target/lancement-jeu.log`.

L'onglet **Classement** de l'espace joueur compte les parties à deux terminées : **1 point**
par victoire (échec et mat, ou adversaire qui quitte la partie), **0 point** pour un match nul
(pat) ou une défaite. Les ex aequo partagent le même rang. Route : `GET /api/v1/classement`.

Pour viser une API sur un autre ordinateur :

```bash
KAPTURE_API_URL=http://192.168.1.20:8080 mvn javafx:run
```

### Sans Docker

L'API peut tourner sur une base H2 en mémoire (les données sont perdues à l'arrêt de l'API) :

```bash
cd kapture-api
$env:KAPTURE_ADMIN_USERNAME = "votre-identifiant"
$env:KAPTURE_ADMIN_PASSWORD = Read-Host "Mot de passe administrateur (12 caractères minimum)"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=h2"
```

### Base MySQL déjà créée avec le schéma d'origine

Si la base `kapture` existe déjà (créée avec l'`init.sql` de la branche `feature/database-sdk`),
ne la supprimez pas et ne relancez pas `init.sql` : appliquez une seule fois le script de mise à
niveau, qui ajoute les colonnes et la table manquantes sans toucher aux données.

```bash
sudo mysql --database=NOM_BASE_EXISTANTE < database/migration_v2.sql
```

Pour une base existante, exécuter ensuite `database/migration_v3.sql` en sélectionnant la même
base (`--database=NOM_BASE_EXISTANTE`). Elle crée `users` et copie les comptes administrateur et
joueur existants sans créer une autre base ni supprimer les anciennes tables.
Exécuter enfin `database/migration_v4.sql` sur cette même base pour rendre facultatives les
informations personnelles des profils joueur générés pour les nouveaux comptes.
Sans cette étape, la création d'un compte sur `/inscription` échoue (`Column 'age' cannot be null`).
`database/migration_v5.sql` ajoute les colonnes des parties à deux joueurs et du classement des
signalements ; l'API les crée aussi seule au démarrage.

Avec la base Docker, un script s'applique ainsi :

```bash
docker exec -i kapture_db mysql -uroot -pkapture kapture < database/migration_v4.sql
```

Au démarrage, l'API ajoute ensuite le jeu `ECHECS`, les joueurs de test et les bugs
expérimentaux s'ils manquent, sans modifier les lignes existantes.

Pour utiliser un MySQL installé sur la machine plutôt que Docker, lancez l'API avec un
utilisateur qui a les droits sur la base `kapture` :

```bash
KAPTURE_DB_USER=kapture KAPTURE_DB_PASSWORD=kapture mvn spring-boot:run
```

## Scénario de démonstration

1. Créer deux comptes joueur sur http://localhost:5173/inscription, puis lancer deux fois le jeu
   et se connecter avec chacun : la partie démarre, et deux sessions « En cours » apparaissent
   dans **Sessions** (l'interface admin se met à jour toute seule).
2. Dans **Pilotage expérimental**, choisir « Reines invisibles » et la session, puis **Activer le scénario**.
3. Dans le jeu, les reines disparaissent en 2 à 3 secondes.
4. Dans le jeu, cliquer **Signaler** et décrire le problème.
5. Le signalement apparaît dans **Signalements** (en 4 secondes au plus), rattaché au scénario.
   **Voir le contexte et classer** affiche :
   - qui signale et qui est l'adversaire, avec leurs couleurs ;
   - le verdict : le joueur **se dénonce** (il a lui-même exploité le bug), **dénonce son
     adversaire**, les deux ont exploité un bug, ou aucune exploitation n'est détectée ;
   - le **journal complet des coups des deux joueurs** (les coups joués en trop sont surlignés),
     y compris quand aucun bug n'était activé ;
   - l'échiquier et les derniers événements vus par le joueur qui signale ;
   - le formulaire de **classement** : statut, comportement observé (l'un des 6 comportements
     de l'**Analyse comportementale**, avec une proposition déduite du verdict) et note.
     Le classement apparaît dans le **Journal** et **prime sur le calcul automatique** de
     l'**Analyse comportementale** : il remplace le comportement de l'exposition concernée
     (le bug rattaché au signalement, ou, si un joueur dénonce son adversaire, le bug activé
     chez cet adversaire). La fenêtre indique quel joueur et quel bug seront reclassés.
     Un signalement peut aussi être **supprimé**
     (bouton sur la carte ou dans la fenêtre).
6. En fin de partie (mat ou départ de l'adversaire), le jeu propose de signaler une anomalie
   puis revient à l'accueil, toujours connecté : **REJOUER** relance la recherche d'un adversaire.

Bugs que le jeu sait appliquer :

| Code | Effet dans le jeu |
| --- | --- |
| `CHRONO_FIGE` | L'horloge du joueur au trait ne décompte plus |
| `COUP_DOUBLE` | Chaque joueur peut jouer deux coups de suite |
| `REINES_INVISIBLES` | Les reines restent en jeu mais ne sont plus affichées |

Pour en ajouter un : une ligne dans la table `BUG` (ou dans `DonneesInitiales.java`), une constante
dans `jeu/.../KaptureConfig.java`, et son effet dans `GameController.java`
avec `kapture.estBugActif("CODE")`.

## API REST

Toutes les routes commencent par `/api/v1`. Les corps de requête et de réponse sont en JSON.

**Utilisées par le jeu (via le SDK)**

| Méthode | Route | Rôle |
| --- | --- | --- |
| POST | `/sessions` | Démarre une session : `{joueurId, jeuId}` → `{sessionId, partieId}` |
| POST | `/sessions/{id}/fin` | Termine la session : `{resultat}` |
| GET | `/sessions/{id}/bugs-actifs` | Bugs activés sur la session : `[{id, code, nom}]` |
| POST | `/evenements/lot` | Enregistre des événements : `{sessionId, events: [{type, horodatage, data}]}` |
| POST | `/signalements` | Signalement du joueur : `{signalement: {...}, evenementsAvant: [...]}` |

**Utilisées par le frontend**

| Méthode | Route | Rôle |
| --- | --- | --- |
| GET | `/admin/scenarios` | Bugs expérimentaux et leurs compteurs |
| GET | `/admin/sessions` | Sessions, du plus récent au plus ancien |
| GET | `/admin/signalements` | Signalements reçus |
| GET | `/admin/signalements/{id}` | Un signalement, les deux joueurs, le journal complet des coups et le verdict |
| PUT | `/admin/signalements/{id}/qualification` | Classe un signalement : `{status, qualification, note}` (qualification = un des 6 comportements) |
| DELETE | `/admin/signalements/{id}` | Supprime un signalement |
| GET | `/admin/journal` | Journal horodaté |
| GET | `/admin/analyse` | Comportements face aux bugs expérimentaux et vrais bugs détectés |
| POST | `/admin/scenarios/{id}/activer` | Active un bug : `{sessionId, admin}` |
| POST | `/admin/scenarios/{id}/desactiver` | Désactive un bug : `{sessionId, admin}` |
| GET | `/sante` | Vérifie que l'API répond |
| POST | `/joueur/lancer-jeu` | (joueur connecté, même ordinateur) Lance le jeu déjà connecté |
| POST | `/auth/jeton-jeu` | (jeu) Échange le jeton de lancement contre l'identité du joueur |

Les erreurs reviennent sous la forme `{"status": 404, "message": "Session inconnue : ..."}`.

**Temps réel : `ws://localhost:8080/ws/partie`** (messages texte)

| Sens | Message | Rôle |
| --- | --- | --- |
| jeu → API | `JOIN:pseudo` | Entre dans la file d'attente |
| API → jeux | `{"action":"GAME_START","couleur":"BLANC","adversaire":"bob","partie":"MAT-…"}` | Deux joueurs attendent : la partie commence. `partie` relie les deux sessions dans l'API |
| jeu → API → adversaire | `MOVE:6,4,4,4,false` | Coup joué (départ, arrivée, trait gardé par le bug « coup double ») |
| API → jeu | `{"action":"OPPONENT_LEFT"}` | L'adversaire s'est déconnecté |

Chaque coup n'est transmis qu'à l'adversaire de la même partie : plusieurs parties peuvent
se jouer en même temps.

Essai rapide sans le jeu :

```bash
curl -X POST localhost:8080/api/v1/sessions -H "Content-Type: application/json" \
     -d '{"joueurId":"JOU-001","jeuId":"ECHECS"}'
curl localhost:8080/api/v1/admin/sessions
```

## Règles de fonctionnement à connaître

- **Parcours d'un signalement** : bouton « Signaler » du jeu → SDK (`reportBug`) →
  `POST /api/v1/signalements` → table `signalement` (description, catégorie, et dans
  `evenements_avant` les 100 derniers événements dont l'état de l'échiquier) →
  `GET /api/v1/admin/signalements` → page **Signalements** du frontend.
- **Rattachement d'un signalement** : il est lié au bug expérimental actif sur la session au moment
  du signalement (ou désactivé depuis moins de 10 minutes), sauf si le jeu a envoyé une anomalie plus
  récente. Sinon il n'est rattaché à aucun scénario et devient un candidat « vrai bug »
  (voir *Détection des bugs connus et inconnus*).
- **Événements liés à un bug** : un événement dont les données contiennent `{"bug": "CODE"}`
  est rattaché à ce bug (colonne `EVENEMENT.bug_id`). Le jeu envoie `BUG_APPLIQUE` quand un bug
  prend effet et `BUG_EXPLOITE` quand le joueur profite du coup double.
- **Fin de session** : la session est close à la fermeture de la fenêtre du jeu (résultat
  `VICTOIRE`, `DEFAITE` ou `ABANDON`), et les bugs encore actifs dessus sont désactivés.
  Le bêta-testeur est supposé jouer les Blancs.
- **API arrêtée** : le jeu reste jouable ; les événements et les signalements sont gardés en
  mémoire et envoyés dès que l'API répond (le jeu affiche « Signalement gardé »). Ils sont perdus
  seulement si le jeu est fermé avant que l'API réponde. Le frontend affiche un bandeau et se
  reconnecte seul.

## Détection des bugs connus et inconnus

Le jeu envoie des **signaux** standard (classe `TypesEvenement` du SDK), l'API les **croise** avec les
signalements des joueurs, et la page **Analyse comportementale** affiche le résultat.

| Événement | Envoyé par | Sens |
| --- | --- | --- |
| `BUG_APPLIQUE` | jeu | un bug expérimental vient de prendre effet |
| `BUG_REMARQUE` | `kapture.bugRemarque(code, …)` | le joueur montre qu'il a vu le bug (ex. il sélectionne une reine invisible) |
| `BUG_EXPLOITE` | `kapture.bugExploite(code, …)` | le joueur profite du bug (coup double joué, plus de 15 s de réflexion gratuite) |
| `INVARIANT_VIOLE` | `kapture.signalerAnomalie(regle, …)` | une règle du jeu est violée **sans** bug expérimental pour l'expliquer |
| `CRASH` | automatique (`kapture.activerCaptureErreurs()`) | erreur Java non gérée dans le jeu |

Règles contrôlées par le jeu d'échecs : `UN_ROI_PAR_CAMP`, `PIECES_EN_PLUS`, `PLUSIEURS_PIECES_PRISES`,
`TOUR_DOUBLE_NON_PREVU`, `CHRONO_NEGATIF`.

**À la réception d'un signalement**, l'API remplit `SIGNALEMENT.classification` :

| Bug expérimental actif (10 min) | Anomalie du jeu (10 min avant) | Classification |
| --- | --- | --- |
| oui | non | `BUG_CONNU` |
| oui | oui, plus récente que le dernier signal du bug | `VRAI_BUG_CONFIRME` |
| oui | oui, mais le bug a envoyé un signal après | `BUG_CONNU` |
| non | oui | `VRAI_BUG_CONFIRME` |
| non | non | `VRAI_BUG_PROBABLE` |

C'est l'événement le plus récent qui l'emporte (`AnalyseComportementale.rattacher`).

Le joueur ne reçoit jamais cette classification.

**Dans `GET /api/v1/admin/analyse`**, chaque bug activé sur une session reçoit un des six comportements
(conscient = remarqué, signalé ou exploité au moins 2 fois ; utilisé = au moins une exploitation), et les
anomalies que personne n'a signalées apparaissent en `VRAI_BUG_NON_SIGNALE`.
La logique est dans `AnalyseComportementale.java`, testée sans base par `mvn test`
(`AnalyseComportementaleTest`).

Base existante : appliquer une fois `database/migration_v3_detection.sql`
(colonne `classification` et deux index sur `EVENEMENT`).

**Tester un vrai bug rapidement** : par défaut, le jeu termine la partie quand un chrono atteint
`00:00`. Pour reproduire volontairement le bug du chrono négatif, activer
`KAPTURE_BUG_CHRONO_NEGATIF=true` : avec `KAPTURE_BUG_CHRONO_NEGATIF=true KAPTURE_TEMPS_PARTIE=20 mvn javafx:run`,
le chrono continue en négatif et l'anomalie `CHRONO_NEGATIF` part au bout de 20 secondes ; signaler
ensuite un problème donne un `VRAI_BUG_CONFIRME`.

## Limites actuelles

- **Démo locale uniquement** : l'inscription utilisateur est ouverte et ne vérifie pas l'adresse e-mail.
  Ne pas exposer cette inscription publiquement sans ajouter une vraie vérification d'identité.
- Le jeu reste une application JavaFX séparée : le navigateur ne peut pas lancer automatiquement
  un programme installé sur l'ordinateur. La page utilisateur fournit l'identifiant lié et la
  commande à exécuter sur un ordinateur équipé de Java 21 et du projet.
- Le nom de l'administratrice est fixé dans `frontend/src/api.ts` (`ADMIN_NAME`).
- Le statut d'un signalement (« À qualifier », « En analyse », « Qualifié ») ne peut pas encore
  être modifié depuis l'interface : tous restent « À qualifier ».
- Les tables `EXPERIENCE`, `RECOMPENSE` et `CLASSEMENT` existent dans le schéma mais ne sont
  pas encore utilisées par l'API.
- Le rattachement d'un signalement se fait sur les événements (le plus récent l'emporte), pas sur le
  texte du joueur : si un bug expérimental envoie un signal après une anomalie, un signalement qui
  décrit l'anomalie sera quand même rattaché au bug expérimental.
- En 1 contre 1, chaque joueur a sa propre session : l'adversaire qui voit l'effet d'un bug
  expérimental et le signale est classé « vrai bug probable ».
- `CHRONO_FIGE` n'a pas de signal « remarqué » : seule l'exploitation (réflexion longue) est mesurée.
