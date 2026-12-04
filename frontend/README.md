# Frontend administrateur Kapture

Interface React + TypeScript + Vite du parcours administrateur et de l'accès joueur. La connexion
utilise une session gérée par l'API REST `kapture-api`; les routes d'administration exigent un
compte administrateur.

## Démarrer

L'API doit tourner sur http://localhost:8080.

```bash
npm install     # la première fois seulement
npm run dev     # http://localhost:5173
```

Vite relaie les appels `/api/...` vers l'API (voir `vite.config.ts`). Pour viser une autre
adresse, créer un fichier `.env.local` contenant `KAPTURE_API_URL=http://autre-machine:8080`.

Version de production : `npm run build`, puis `npm run preview` pour la prévisualiser.

## Organisation

```text
src/
├── api.ts          Client de l'API : tous les appels REST et la mise en forme des données
├── hooks.ts        useLiveData : chargement + rafraîchissement automatique toutes les 4 s
├── types.ts        Types des objets affichés
├── components/     AdminLayout (menu, en-tête, bandeau « API injoignable »), PageTitle
├── pages/          Une page par fonctionnalité
└── routes/         Déclaration des routes React Router
```

| URL | Page | Données |
| --- | --- | --- |
| `/admin` | Tableau de bord | API |
| `/admin/pilotage` | Pilotage expérimental | API (activation / désactivation) |
| `/admin/sessions` | Sessions | API |
| `/admin/signalements` | Signalements | API |
| `/admin/synthese` | Synthèse | API |
| `/admin/journal` | Journal d'activité | API |
| `/admin/analyse` | Analyse comportementale | pourcentages de démonstration |
| `/login` | Connexion administrateur ou joueur | session API |
| `/inscription` | Création d'un compte utilisateur (rôle `user`) | session API |
| `/joueur` | Identifiant joueur lié et instructions de lancement JavaFX | — |

Les pages n'appellent jamais `fetch` directement : elles passent par `adminApi` (`src/api.ts`).
