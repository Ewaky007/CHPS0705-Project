export type ViewKey = 'dashboard' | 'pilotage' | 'sessions' | 'signalements' | 'analyse' | 'synthese' | 'journal'
export type SessionStatus = 'En cours' | 'Terminée' | 'En attente'
export type ReportStatus = 'À qualifier' | 'En analyse' | 'Qualifié'

/** Bug expérimental pilotable depuis l'interface (table "bug" côté API). */
export interface Scenario {
  id: string
  /** Identifiant technique appliqué par le jeu, ex. CHRONO_FIGE */
  code: string
  name: string
  description: string
  category: string
  severity: string
  /** Vrai si le bug avantage le joueur */
  advantageous: boolean
  /** Vrai si le scénario est actif sur au moins une session */
  active: boolean
  /** Nombre total d'activations */
  activations: number
  /** Nombre de sessions distinctes sur lesquelles il a été activé */
  sessions: number
  /** Nombre de signalements rattachés à ce scénario */
  reports: number
  /** Identifiants des sessions sur lesquelles il est actif en ce moment */
  activeSessions: string[]
}

export interface Session {
  id: string
  player: string
  game: string
  /** Date de démarrage mise en forme, ex. « Aujourd’hui, 14:32 » */
  startedAt: string
  /** Date de démarrage en millisecondes (pour les calculs) */
  startedAtMs: number
  duration: string
  status: SessionStatus
  /** Scénarios activés pendant la session, ou « Aucun scénario » */
  scenario: string
  events: number
  /** Vrai si le joueur a envoyé au moins un signalement */
  report: boolean
}

export interface Report {
  id: string
  sessionId: string
  player: string
  /** Scénario auquel le signalement est rattaché, ou « Aucun scénario » */
  scenario: string
  /** Catégorie choisie par le jeu, ex. ANOMALIE */
  category: string
  title: string
  excerpt: string
  status: ReportStatus
  /** Date du signalement mise en forme, ex. « Il y a 24 min » */
  createdAt: string
  createdAtMs: number
  /** Secondes entre l'activation du scénario et le signalement (null si non rattaché) */
  delaySeconds: number | null
}

/** Événement de jeu envoyé avec un signalement (coup joué, bug appliqué, état du plateau...). */
export interface ReportEvent {
  type: string
  /** Libellé lisible, ex. « Coup : Pion blanc e2 → e4 » */
  label: string
  /** Heure mise en forme, ex. « 14:32:08 » (vide si inconnue) */
  time: string
  data: unknown
}

export interface BoardPiece {
  type: string
  couleur: string
  /** [ligne, colonne], ligne 0 = rangée 8 (côté Noirs) */
  position: [number, number]
}

/** Échiquier tel qu'il était quand le joueur a fait son signalement. */
export interface BoardState {
  activePlayer: string
  moves: string[]
  pieces: BoardPiece[]
}

export interface ReportDetail {
  report: Report
  events: ReportEvent[]
  board: BoardState | null
}

export interface Activity {
  timestamp: number
  /** Heure mise en forme, ex. « 14:32:08 » */
  time: string
  title: string
  detail: string
  tone: 'blue' | 'green' | 'orange' | 'purple'
  /** Administrateur à l'origine de l'action (null pour une action du jeu) */
  admin: string | null
}

export type ProfileCode =
  | 'DECLARATION_IMMEDIATE'
  | 'EXPLOITATION_SIGNALEE'
  | 'OBSERVATION_SILENCIEUSE'
  | 'EXPLOITATION_VOLONTAIRE'
  | 'UTILISATION_NON_IDENTIFIEE'
  | 'EXPOSITION_SANS_REACTION'

export interface BehaviourProfile {
  code: ProfileCode
  title: string
  description: string
  count: number
}

export interface BugExposure {
  sessionId: string
  player: string
  scenarioId: string
  scenario: string
  advantageous: boolean
  noticed: boolean
  exploitations: number
  exploitationsBeforeReport: number
  reported: boolean
  delaySeconds: number | null
  profile: ProfileCode
}

export type RealBugClassification = 'VRAI_BUG_CONFIRME' | 'VRAI_BUG_NON_SIGNALE' | 'VRAI_BUG_PROBABLE'

export interface RealBug {
  sessionId: string
  player: string
  source: 'ANOMALIE' | 'SIGNALEMENT'
  rule: string | null
  description: string | null
  detectedAt: number
  occurrences: number
  classification: RealBugClassification
  reportId: string | null
}

export interface Analysis {
  sessionCount: number
  exposureCount: number
  profiles: BehaviourProfile[]
  exposures: BugExposure[]
  realBugs: RealBug[]
}
