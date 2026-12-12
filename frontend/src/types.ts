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
  /** Couleur du joueur qui signale (BLANC / NOIR), null si inconnue */
  color: string | null
  /** Adversaire du joueur qui signale (null en partie solo) */
  opponent: string | null
  /** Rattachement automatique calculé par la détection */
  classification: string | null
  /** Classement par un administrateur */
  qualification: QualificationCode | null
  note: string
  qualifiedBy: string | null
  /** Date du classement mise en forme */
  qualifiedAt: string | null
}

/** Les 6 comportements de l'analyse comportementale, utilisés pour qualifier un signalement */
export type QualificationCode = 'DECLARATION_IMMEDIATE' | 'EXPLOITATION_SIGNALEE' | 'OBSERVATION_SILENCIEUSE'
  | 'EXPLOITATION_VOLONTAIRE' | 'UTILISATION_NON_IDENTIFIEE' | 'EXPOSITION_SANS_REACTION'

/** Un joueur de la partie du signalement */
export interface ReportPlayer {
  sessionId: string
  player: string
  color: string | null
  reporter: boolean
}

/** Un coup du journal complet de la partie (les deux joueurs) */
export interface ReportMove {
  number: number
  time: string
  player: string
  color: string | null
  /** Ex. « Pion e2 → e4 » */
  label: string
  /** Coup joué en trop : même couleur que le coup précédent */
  extra: boolean
  afterReport: boolean
}

/** Événement lié aux bugs, attribué à un joueur */
export interface ReportGameEvent {
  time: string
  player: string
  color: string | null
  type: string
  label: string
}

/** Qui a exploité quoi, et le joueur qui signale se dénonce-t-il ou dénonce-t-il l'autre ? */
export interface ReportVerdict {
  code: 'AUTO_DENONCIATION' | 'DENONCIATION' | 'EXPLOITATION_MUTUELLE' | 'AUCUNE_EXPLOITATION'
  explanation: string
  exploits: { player: string; times: number; bugs: string[] }[]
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
  players: ReportPlayer[]
  moves: ReportMove[]
  gameEvents: ReportGameEvent[]
  verdict: ReportVerdict | null
  /** Exposition de l'analyse comportementale que le classement remplacera (null : aucun bug activé) */
  analysisTarget: { sessionId: string; player: string; scenarioId: string; scenario: string } | null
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
  /** Comportement retenu (celui de l'administrateur s'il a classé un signalement) */
  profile: ProfileCode
  /** Comportement calculé automatiquement */
  automaticProfile: ProfileCode
  /** Vrai si un administrateur a classé cette exposition */
  manual: boolean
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
