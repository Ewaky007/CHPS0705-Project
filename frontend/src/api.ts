import type { QualificationCode, ReportGameEvent, ReportMove, ReportPlayer, ReportVerdict, Activity, Analysis, BoardPiece, BoardState, Report, ReportDetail, ReportEvent, ReportStatus, Scenario, Session, SessionStatus } from './types'

/**
 * Client de l'API REST Kapture.
 * En développement, Vite relaie /api vers http://localhost:8080 (voir vite.config.ts).
 * Les pages n'appellent jamais fetch directement : tout passe par `adminApi`.
 */
const API = '/api/v1'

export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

const UNREACHABLE = 'L’API Kapture ne répond pas. Vérifiez qu’elle est démarrée (port 8080).'

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  let response: Response
  try {
    const headers = new Headers(init?.headers)
    headers.set('Content-Type', 'application/json')
    const method = (init?.method ?? 'GET').toUpperCase()
    const csrf = document.cookie.split('; ').find((cookie) => cookie.startsWith('XSRF-TOKEN='))?.slice('XSRF-TOKEN='.length)
    if (!['GET', 'HEAD', 'OPTIONS'].includes(method) && csrf) {
      headers.set('X-XSRF-TOKEN', decodeURIComponent(csrf))
    }
    response = await fetch(API + path, { ...init, credentials: 'same-origin', headers })
  } catch {
    throw new ApiError(0, UNREACHABLE)
  }
  if (!response.ok) {
    if (response.status === 401 && !path.startsWith('/auth/login') && !path.startsWith('/auth/me')) {
      window.dispatchEvent(new Event('kapture:unauthorized'))
    }
    // 502/503/504 : le relais de Vite n'atteint pas l'API ; 500 : l'API a planté sur cette requête
    let message = [502, 503, 504].includes(response.status) ? UNREACHABLE
      : response.status >= 500 ? `Erreur interne de l’API (${response.status}) : consultez le terminal de l’API.`
      : `Erreur ${response.status}`
    try {
      const body: unknown = await response.json()
      if (body && typeof body === 'object' && 'message' in body && typeof body.message === 'string') {
        message = body.message
      } else if (body && typeof body === 'object' && 'detail' in body && typeof body.detail === 'string') {
        message = body.detail
      }
    } catch {
      // réponse sans corps JSON : on garde le message par défaut
    }
    throw new ApiError(response.status, message)
  }
  // Certaines routes répondent sans contenu (204, ou 200 vide comme la déconnexion)
  const text = await response.text()
  if (!text.trim()) return undefined as T
  return JSON.parse(text) as T
}

const post = (path: string, body: unknown) => request<void>(path, { method: 'POST', body: JSON.stringify(body) })

export interface AuthenticatedUser {
  username: string
  role: 'ADMIN' | 'PLAYER'
  playerLinked: boolean
  playerId: string | null
}

/** Une ligne du classement des joueurs. */
export interface RankingRow {
  rank: number
  playerId: string
  player: string
  games: number
  wins: number
  draws: number
  losses: number
  points: number
}

/** Actions de l'espace joueur. */
export const playerApi = {
  /** Classement : 1 point par victoire (mat ou abandon de l'adversaire), 0 pour un nul ou une défaite. */
  async getRanking(): Promise<RankingRow[]> {
    return request<RankingRow[]>('/classement')
  },
  /** Demande à l'API de lancer le jeu sur cet ordinateur, déjà connecté au compte du joueur. */
  async launchGame(): Promise<string> {
    const reponse = await request<{ message: string }>('/joueur/lancer-jeu', { method: 'POST', body: '{}' })
    return reponse.message
  },
}

export const authApi = {
  async login(username: string, password: string): Promise<AuthenticatedUser> {
    await request<{ token: string }>('/auth/csrf')
    const user = await request<AuthenticatedUser>('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username, password }),
    })
    await request<{ token: string }>('/auth/csrf')
    return user
  },
  async registerPlayer(playerId: string, email: string, password: string): Promise<AuthenticatedUser> {
    await request<{ token: string }>('/auth/csrf')
    const user = await request<AuthenticatedUser>('/auth/player/register', {
      method: 'POST',
      body: JSON.stringify({ playerId, email, password }),
    })
    await request<{ token: string }>('/auth/csrf')
    return user
  },
  async registerUser(username: string, password: string): Promise<AuthenticatedUser> {
    await request<{ token: string }>('/auth/csrf')
    const user = await request<AuthenticatedUser>('/auth/register', {
      method: 'POST',
      body: JSON.stringify({ username, password }),
    })
    await request<{ token: string }>('/auth/csrf')
    return user
  },
  me(): Promise<AuthenticatedUser> {
    return request<AuthenticatedUser>('/auth/me')
  },
  async logout(): Promise<void> {
    await post('/auth/logout', {})
  },
  status(): Promise<{ configured: boolean }> {
    return request<{ configured: boolean }>('/auth/status')
  },
}

// ---------------------------------------------------------------- formats renvoyés par l'API

interface ApiSession {
  id: string
  player: string
  game: string
  startedAt: number
  endedAt: number | null
  status: 'EN_COURS' | 'TERMINEE'
  scenarios: string[]
  events: number
  reports: number
}

interface ApiReport {
  id: string
  sessionId: string
  player: string
  scenario: string | null
  category: string | null
  description: string | null
  status: string
  createdAt: number
  delaySeconds: number | null
  color: string | null
  opponent: string | null
  classification: string | null
  qualification: string | null
  note: string | null
  qualifiedBy: string | null
  qualifiedAt: number | null
}

interface ApiReportDetail {
  report: ApiReport
  events: { type: string; timestamp: number | null; data: unknown }[]
  players?: ReportPlayer[]
  moves?: { number: number; timestamp: number; player: string; color: string | null; piece: string | null; from: unknown; to: unknown; extra: boolean; afterReport: boolean }[]
  gameEvents?: { timestamp: number; player: string; color: string | null; type: string; data: unknown }[]
  verdict?: ReportVerdict | null
  analysisTarget?: ReportDetail['analysisTarget']
}

/** Qualifications d'un signalement : les 6 comportements de l'analyse comportementale. */
export const QUALIFICATIONS: Record<QualificationCode, string> = {
  DECLARATION_IMMEDIATE: '1 · Déclaration immédiate',
  EXPLOITATION_SIGNALEE: '2 · Exploitation signalée',
  OBSERVATION_SILENCIEUSE: '3 · Observation silencieuse',
  EXPLOITATION_VOLONTAIRE: '4 · Exploitation volontaire',
  UTILISATION_NON_IDENTIFIEE: '5 · Utilisation non identifiée',
  EXPOSITION_SANS_REACTION: '6 · Exposition sans réaction',
}

/** Définition de chaque comportement (conscience · utilisation · signalement). */
export const QUALIFICATION_DESCRIPTIONS: Record<QualificationCode, string> = {
  DECLARATION_IMMEDIATE: 'Conscient · ne l’utilise pas · signale',
  EXPLOITATION_SIGNALEE: 'Conscient · l’utilise · signale',
  OBSERVATION_SILENCIEUSE: 'Conscient · ne l’utilise pas · ne signale pas',
  EXPLOITATION_VOLONTAIRE: 'Conscient · l’utilise · ne signale pas',
  UTILISATION_NON_IDENTIFIEE: 'Non conscient · l’utilise · sans signalement attendu',
  EXPOSITION_SANS_REACTION: 'Non conscient · ne l’utilise pas · sans signalement attendu',
}

/** Statut affiché → code attendu par l'API. */
export const STATUS_CODES: Record<ReportStatus, string> = { 'À qualifier': 'A_QUALIFIER', 'En analyse': 'EN_ANALYSE', 'Qualifié': 'QUALIFIE' }

/** « BLANC » → « Blancs », « NOIR » → « Noirs » */
export const colorName = (color: string | null | undefined) => color === 'NOIR' ? 'Noirs' : color === 'BLANC' ? 'Blancs' : 'couleur inconnue'

interface ApiActivity {
  timestamp: number
  title: string
  detail: string
  tone: Activity['tone']
  admin: string | null
}

// ---------------------------------------------------------------- mise en forme

const two = (value: number) => String(value).padStart(2, '0')
const clock = (date: Date) => `${two(date.getHours())}:${two(date.getMinutes())}`
const startOfDay = (date: Date) => new Date(date.getFullYear(), date.getMonth(), date.getDate()).getTime()
const DAY = 24 * 60 * 60 * 1000

/** « Aujourd’hui, 14:32 », « Hier, 18:14 » ou « 12/11/2026, 09:05 » */
export function formatDateTime(ms: number): string {
  const date = new Date(ms)
  const days = Math.round((startOfDay(new Date()) - startOfDay(date)) / DAY)
  if (days === 0) return `Aujourd’hui, ${clock(date)}`
  if (days === 1) return `Hier, ${clock(date)}`
  return `${date.toLocaleDateString('fr-FR')}, ${clock(date)}`
}

/** « Il y a 24 min » pour moins d'une heure, sinon la date */
function formatRelative(ms: number): string {
  const minutes = Math.floor((Date.now() - ms) / 60000)
  if (minutes < 1) return 'À l’instant'
  if (minutes < 60) return `Il y a ${minutes} min`
  return formatDateTime(ms)
}

function formatDuration(startMs: number, endMs: number): string {
  const minutes = Math.max(0, Math.floor((endMs - startMs) / 60000))
  if (minutes < 1) return '< 1 min'
  if (minutes < 60) return `${minutes} min`
  return `${Math.floor(minutes / 60)} h ${two(minutes % 60)}`
}

const SESSION_STATUS: Record<ApiSession['status'], SessionStatus> = { EN_COURS: 'En cours', TERMINEE: 'Terminée' }
const REPORT_STATUS: Record<string, ReportStatus> = { A_QUALIFIER: 'À qualifier', EN_ANALYSE: 'En analyse', QUALIFIE: 'Qualifié' }

function toSession(s: ApiSession): Session {
  return {
    id: s.id,
    player: s.player,
    game: s.game,
    startedAt: formatDateTime(s.startedAt),
    startedAtMs: s.startedAt,
    duration: formatDuration(s.startedAt, s.endedAt ?? Date.now()),
    status: SESSION_STATUS[s.status] ?? 'En attente',
    scenario: s.scenarios.length > 0 ? s.scenarios.join(', ') : 'Aucun scénario',
    events: s.events,
    report: s.reports > 0,
  }
}

function toReport(r: ApiReport): Report {
  const description = (r.description ?? '').trim()
  // Titre = première phrase de la description du joueur (60 caractères au plus)
  const firstSentence = description.split(/[.!?\n]/)[0].trim()
  const title = firstSentence.length > 60 ? `${firstSentence.slice(0, 57)}…` : firstSentence
  return {
    id: r.id,
    sessionId: r.sessionId,
    player: r.player,
    scenario: r.scenario ?? 'Aucun scénario',
    category: r.category ?? 'Non précisée',
    title: title || 'Signalement sans description',
    excerpt: description || 'Le joueur n’a pas décrit le problème.',
    status: REPORT_STATUS[r.status] ?? 'À qualifier',
    createdAt: formatRelative(r.createdAt),
    createdAtMs: r.createdAt,
    delaySeconds: r.delaySeconds,
    color: r.color ?? null,
    opponent: r.opponent ?? null,
    classification: r.classification ?? null,
    qualification: r.qualification && r.qualification in QUALIFICATIONS ? r.qualification as QualificationCode : null,
    note: r.note ?? '',
    qualifiedBy: r.qualifiedBy ?? null,
    qualifiedAt: r.qualifiedAt ? formatDateTime(r.qualifiedAt) : null,
  }
}

// ---------------------------------------------------------------- contexte d'un signalement

const PIECE_NAMES: Record<string, string> = { ROI: 'Roi', REINE: 'Reine', TOUR: 'Tour', FOU: 'Fou', CAVALIER: 'Cavalier', PION: 'Pion' }
const BUG_NAMES: Record<string, string> = { CHRONO_FIGE: 'Chrono figé', COUP_DOUBLE: 'Coup double', REINES_INVISIBLES: 'Reines invisibles' }

const isRecord = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null && !Array.isArray(value)

/** [ligne, colonne] du jeu → notation d'échecs : [6, 4] → « e2 » */
function square(value: unknown): string {
  if (!Array.isArray(value) || value.length !== 2) return '?'
  const [row, col] = value as number[]
  return `${'abcdefgh'[col] ?? '?'}${8 - row}`
}

/** Libellé lisible d'un événement envoyé par le jeu. */
function describeEvent(type: string, data: unknown): string {
  const d = isRecord(data) ? data : {}
  switch (type) {
    case 'COUP': {
      const piece = PIECE_NAMES[String(d.piece)] ?? String(d.piece)
      const color = d.couleur === 'NOIR' ? 'noir' : 'blanc'
      return `Coup : ${piece} ${color} ${square(d.de)} → ${square(d.vers)}`
    }
    case 'BUG_APPLIQUE': return `Bug appliqué dans le jeu : ${BUG_NAMES[String(d.bug)] ?? String(d.bug)}`
    case 'BUG_EXPLOITE': return `Le joueur a profité du bug : ${BUG_NAMES[String(d.bug)] ?? String(d.bug)}`
    case 'ETAT_PLATEAU': return 'État de l’échiquier capturé au moment du signalement'
    case 'ECHEC_ET_MAT': return `Échec et mat : victoire des ${String(d.vainqueur ?? '?').toLowerCase()}`
    case 'TEMPS_ECOULE': return `Temps écoulé : victoire des ${String(d.vainqueur ?? '?').toLowerCase()}`
    case 'ABANDON': return 'Le joueur a abandonné la partie'
    case 'ABANDON_ADVERSE': return 'L’adversaire a abandonné la partie'
    case 'PROPOSITION_NUL': return 'Proposition de match nul envoyée'
    case 'MATCH_NUL': return 'Partie terminée par un match nul'
    case 'PARTIE_GAGNEE': return 'Partie gagnée'
    case 'PARTIE_PERDUE': return 'Partie perdue'
    case 'BUG_REMARQUE': return `Le joueur a remarqué le bug : ${BUG_NAMES[String(d.bug)] ?? String(d.bug)}`
    case 'INVARIANT_VIOLE': return `Règle du jeu violée : ${String(d.regle ?? d.rule ?? '?')}`
    case 'ADVERSAIRE_PARTI': return 'L’adversaire a quitté la partie'
    case 'CRASH': return 'Erreur du jeu'
    default: return type
  }
}

/** Échiquier contenu dans le dernier événement ETAT_PLATEAU, s'il y en a un. */
function extractBoard(events: ApiReportDetail['events']): BoardState | null {
  const last = [...events].reverse().find((e) => e.type === 'ETAT_PLATEAU' && isRecord(e.data))
  if (!last || !isRecord(last.data)) return null
  const { joueurActif, historique, pieces } = last.data
  if (!Array.isArray(pieces)) return null
  return {
    activePlayer: String(joueurActif ?? ''),
    moves: Array.isArray(historique) ? historique.map(String) : [],
    pieces: pieces.filter((p): p is BoardPiece => isRecord(p) && Array.isArray(p.position) && p.position.length === 2),
  }
}

function toReportDetail(d: ApiReportDetail): ReportDetail {
  const events: ReportEvent[] = d.events.map((e) => {
    const date = e.timestamp === null ? null : new Date(e.timestamp)
    return { type: e.type, label: describeEvent(e.type, e.data), time: date ? `${clock(date)}:${two(date.getSeconds())}` : '', data: e.data }
  })
  const time = (ms: number) => { const date = new Date(ms); return `${clock(date)}:${two(date.getSeconds())}` }
  const moves: ReportMove[] = (d.moves ?? []).map((m) => ({
    number: m.number,
    time: time(m.timestamp),
    player: m.player,
    color: m.color,
    label: `${PIECE_NAMES[String(m.piece)] ?? m.piece ?? '?'} ${square(m.from)} → ${square(m.to)}`,
    extra: m.extra,
    afterReport: m.afterReport,
  }))
  const gameEvents: ReportGameEvent[] = (d.gameEvents ?? []).map((e) => ({
    time: time(e.timestamp), player: e.player, color: e.color, type: e.type, label: describeEvent(e.type, e.data),
  }))
  return { report: toReport(d.report), events, board: extractBoard(d.events), players: d.players ?? [], moves, gameEvents, verdict: d.verdict ?? null, analysisTarget: d.analysisTarget ?? null }
}

function toActivity(a: ApiActivity): Activity {
  const date = new Date(a.timestamp)
  return { ...a, time: `${clock(date)}:${two(date.getSeconds())}` }
}

// ---------------------------------------------------------------- appels

export const adminApi = {
  async getScenarios(): Promise<Scenario[]> {
    return request<Scenario[]>('/admin/scenarios')
  },
  async getSessions(): Promise<Session[]> {
    return (await request<ApiSession[]>('/admin/sessions')).map(toSession)
  },
  async getReports(): Promise<Report[]> {
    return (await request<ApiReport[]>('/admin/signalements')).map(toReport)
  },
  /** Un signalement avec l'historique des événements et l'échiquier envoyés par le jeu. */
  async getReportDetail(id: string): Promise<ReportDetail> {
    return toReportDetail(await request<ApiReportDetail>(`/admin/signalements/${encodeURIComponent(id)}`))
  },
  /** Journal : commandes administrateur, signalements, débuts et fins de session (du plus récent au plus ancien). */
  /** Classe un signalement : statut, qualification et note de l'administrateur. */
  async qualifyReport(id: string, status: ReportStatus, qualification: QualificationCode | null, note: string): Promise<Report> {
    const saved = await request<ApiReport>(`/admin/signalements/${encodeURIComponent(id)}/qualification`, {
      method: 'PUT',
      body: JSON.stringify({ status: STATUS_CODES[status], qualification, note }),
    })
    return toReport(saved)
  },
  /** Supprime définitivement un signalement. */
  async deleteReport(id: string): Promise<void> {
    await request<void>(`/admin/signalements/${encodeURIComponent(id)}`, { method: 'DELETE' })
  },
  async getActivities(): Promise<Activity[]> {
    return (await request<ApiActivity[]>('/admin/journal')).map(toActivity)
  },
  async getAnalysis(): Promise<Analysis> {
    return request<Analysis>('/admin/analyse')
  },
  async activateScenario(scenarioId: string, sessionId: string): Promise<void> {
    await post(`/admin/scenarios/${encodeURIComponent(scenarioId)}/activer`, { sessionId })
  },
  async deactivateScenario(scenarioId: string, sessionId: string): Promise<void> {
    await post(`/admin/scenarios/${encodeURIComponent(scenarioId)}/desactiver`, { sessionId })
  },
  /** Vrai si l'API répond. */
  async isOnline(): Promise<boolean> {
    try {
      await request<unknown>('/sante')
      return true
    } catch {
      return false
    }
  },
}
