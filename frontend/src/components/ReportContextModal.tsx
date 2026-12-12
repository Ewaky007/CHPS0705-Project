import { useEffect, useState } from 'react'
import { adminApi, colorName, QUALIFICATION_DESCRIPTIONS, QUALIFICATIONS } from '../api'
import type { BoardState, QualificationCode, Report, ReportDetail, ReportStatus, ReportVerdict } from '../types'

const SYMBOLS: Record<string, Record<string, string>> = {
  BLANC: { ROI: '♔', REINE: '♕', TOUR: '♖', FOU: '♗', CAVALIER: '♘', PION: '♙' },
  NOIR: { ROI: '♚', REINE: '♛', TOUR: '♜', FOU: '♝', CAVALIER: '♞', PION: '♟' },
}

/** Échiquier en lecture seule, orienté comme dans le jeu (Blancs en bas). */
function MiniBoard({ board }: { board: BoardState }) {
  const cells = Array.from({ length: 64 }, (_, index) => {
    const row = Math.floor(index / 8)
    const col = index % 8
    const piece = board.pieces.find((p) => p.position[0] === row && p.position[1] === col)
    return <div key={index} className={`mini-cell ${(row + col) % 2 === 0 ? 'light' : 'dark'}`}>{piece ? SYMBOLS[piece.couleur]?.[piece.type] ?? '?' : ''}</div>
  })
  return <div className="mini-board" aria-label="Échiquier au moment du signalement">{cells}</div>
}

const formatDelay = (seconds: number) => `${Math.floor(seconds / 60)} min ${String(seconds % 60).padStart(2, '0')} s`

const VERDICT_TITLES: Record<string, string> = {
  AUTO_DENONCIATION: 'Auto-dénonciation',
  DENONCIATION: 'Dénonciation de l’adversaire',
  EXPLOITATION_MUTUELLE: 'Les deux joueurs ont exploité un bug',
  AUCUNE_EXPLOITATION: 'Aucune exploitation détectée',
}
const VERDICT_TONES: Record<string, string> = {
  AUTO_DENONCIATION: 'green', DENONCIATION: 'orange', EXPLOITATION_MUTUELLE: 'purple', AUCUNE_EXPLOITATION: 'neutral',
}
const STATUSES: ReportStatus[] = ['À qualifier', 'En analyse', 'Qualifié']

/**
 * Comportement proposé d'après le verdict et le joueur dont l'exposition sera classée :
 * - celui qui signale : il est conscient du bug ; reste à savoir s'il l'a utilisé ;
 * - l'adversaire dénoncé : il a utilisé le bug sans le signaler.
 */
function suggestion(verdict: ReportVerdict | null, targetIsReporter: boolean): QualificationCode | '' {
  if (!verdict) return ''
  if (!targetIsReporter) return verdict.code === 'DENONCIATION' || verdict.code === 'EXPLOITATION_MUTUELLE' ? 'EXPLOITATION_VOLONTAIRE' : ''
  if (verdict.code === 'AUTO_DENONCIATION' || verdict.code === 'EXPLOITATION_MUTUELLE') return 'EXPLOITATION_SIGNALEE'
  return 'DECLARATION_IMMEDIATE'
}

/** Formulaire de classement d'un signalement par l'administrateur. */
function QualificationForm({ report, verdict, target, onSaved, onDeleted }: { report: Report; verdict: ReportVerdict | null; target: ReportDetail['analysisTarget']; onSaved: (report: Report) => void; onDeleted: () => void }) {
  const targetIsReporter = !target || target.sessionId === report.sessionId
  const proposed = suggestion(verdict, targetIsReporter)
  const [status, setStatus] = useState<ReportStatus>(report.status === 'À qualifier' ? 'Qualifié' : report.status)
  const [qualification, setQualification] = useState<QualificationCode | ''>(report.qualification ?? proposed)
  const [note, setNote] = useState(report.note)
  const [message, setMessage] = useState('')
  const [saving, setSaving] = useState(false)

  const save = async () => {
    setSaving(true)
    setMessage('')
    try {
      const saved = await adminApi.qualifyReport(report.id, status, qualification || null, note)
      setMessage('Classement enregistré.')
      onSaved(saved)
    } catch (error) {
      setMessage(error instanceof Error ? error.message : 'Enregistrement impossible.')
    } finally {
      setSaving(false)
    }
  }

  const remove = async () => {
    if (!window.confirm(`Supprimer définitivement le signalement ${report.id} ?`)) return
    setSaving(true)
    setMessage('')
    try {
      await adminApi.deleteReport(report.id)
      onDeleted()
    } catch (error) {
      setMessage(error instanceof Error ? error.message : 'Suppression impossible.')
      setSaving(false)
    }
  }

  return <section className="qualify-panel">
    <h3>Classer ce signalement</h3>
    <p className={`target-note-box ${target ? '' : 'muted-box'}`}>{target
      ? <>Ce classement <b>remplace</b>, dans l’Analyse comportementale, le comportement de <b>{target.player}</b> face au bug « <b>{target.scenario}</b> »{targetIsReporter ? '.' : ' (l’adversaire dénoncé).'}</>
      : <>Aucun bug expérimental n’était activé sur cette partie : ce classement est enregistré mais ne modifie pas l’Analyse comportementale.</>}</p>
    {report.qualifiedBy && <p className="empty-note">Dernier classement par {report.qualifiedBy}, {report.qualifiedAt}.</p>}
    <div className="qualify-grid">
      <label className="field-label" htmlFor="qualify-status">Statut</label>
      <select id="qualify-status" className="large-select" value={status} onChange={(e) => setStatus(e.target.value as ReportStatus)}>
        {STATUSES.map((s) => <option key={s} value={s}>{s}</option>)}
      </select>
      <label className="field-label" htmlFor="qualify-type">Comportement observé</label>
      <select id="qualify-type" className="large-select" value={qualification} onChange={(e) => setQualification(e.target.value as QualificationCode | '')}>
        <option value="">— Pas encore qualifié —</option>
        {(Object.keys(QUALIFICATIONS) as QualificationCode[]).map((code) => <option key={code} value={code}>{QUALIFICATIONS[code]}{code === proposed ? ' (proposé)' : ''}</option>)}
      </select>
      {qualification && <p className="empty-note">{QUALIFICATION_DESCRIPTIONS[qualification]}</p>}
      <label className="field-label" htmlFor="qualify-note">Note (facultative)</label>
      <textarea id="qualify-note" className="qualify-note" rows={3} value={note} maxLength={2000} onChange={(e) => setNote(e.target.value)} placeholder="Ex. : triche confirmée, le joueur a rejoué deux fois au coup 12." />
    </div>
    <div className="control-actions">
      <button className="button primary" onClick={() => void save()} disabled={saving}>{saving ? 'Enregistrement…' : 'Enregistrer le classement'}</button>
      <button className="button danger" onClick={() => void remove()} disabled={saving}>Supprimer le signalement</button>
      {message && <span className="empty-note">{message}</span>}
    </div>
  </section>
}

/** Fenêtre « Voir le contexte » : les deux joueurs, le journal complet de la partie et le classement. */
export function ReportContextModal({ reportId, onClose, onChanged }: { reportId: string; onClose: () => void; onChanged?: () => void }) {
  const [detail, setDetail] = useState<ReportDetail | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    adminApi.getReportDetail(reportId).then(setDetail).catch((e: unknown) => setError(e instanceof Error ? e.message : 'Chargement impossible.'))
  }, [reportId])

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => { if (event.key === 'Escape') onClose() }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])

  const report = detail?.report
  const reporter = detail?.players.find((p) => p.reporter)
  const opponent = detail?.players.find((p) => !p.reporter)
  const who = (player: string, color: string | null) => `${player} (${colorName(color)})`
  // Événements envoyés par le joueur qui signale, du plus récent au plus ancien
  const events = detail ? [...detail.events].reverse().slice(0, 25) : []

  return <div className="modal-backdrop" onClick={onClose}>
    <div className="modal wide" role="dialog" aria-modal="true" aria-label="Contexte du signalement" onClick={(event) => event.stopPropagation()}>
      <button className="modal-close" onClick={onClose} aria-label="Fermer">✕</button>
      <p className="eyebrow">CONTEXTE DU SIGNALEMENT · {reportId}</p>
      {error && <p className="method-note">{error}</p>}
      {!detail && !error && <p className="empty-note">Chargement…</p>}
      {report && detail && <>
        <h2>{report.title}</h2>
        <p className="report-description">{report.excerpt}</p>

        <div className="players-row">
          <div className="player-chip reporter"><small>SIGNALÉ PAR</small><b>{reporter ? who(reporter.player, reporter.color) : report.player}</b></div>
          <div className="player-chip"><small>ADVERSAIRE</small><b>{opponent ? who(opponent.player, opponent.color) : 'Aucun (partie solo ou ancienne session)'}</b></div>
        </div>

        {detail.verdict && <div className={`verdict-box ${VERDICT_TONES[detail.verdict.code] ?? 'neutral'}`}>
          <b>{VERDICT_TITLES[detail.verdict.code] ?? detail.verdict.code}</b>
          <p>{detail.verdict.explanation}</p>
        </div>}

        <div className="modal-summary">
          <span>Session</span><b>{report.sessionId}</b>
          <span>Scénario rattaché</span><b>{report.scenario}</b>
          <span>Catégorie</span><b>{report.category}</b>
          <span>Reçu</span><b>{report.createdAt}</b>
          <span>Délai depuis l’activation</span><b>{report.delaySeconds === null ? '—' : formatDelay(report.delaySeconds)}</b>
        </div>

        <section>
          <h3>Journal complet de la partie ({detail.moves.length} coups)</h3>
          {detail.moves.length === 0 && <p className="empty-note">Aucun coup enregistré pour cette partie.</p>}
          {detail.moves.length > 0 && <div className="table-wrap moves-table"><table><thead><tr><th>N°</th><th>Heure</th><th>Joueur</th><th>Coup</th><th>Remarque</th></tr></thead><tbody>
            {detail.moves.map((m) => <tr key={m.number} className={m.extra ? 'move-extra' : m.afterReport ? 'move-after' : ''}>
              <td>{m.number}</td><td>{m.time}</td><td><b>{m.player}</b><small>{colorName(m.color)}{reporter && m.player === reporter.player ? ' · signale' : ''}</small></td><td>{m.label}</td>
              <td>{m.extra ? <span className="badge orange">Coup en trop</span> : m.afterReport ? <span className="badge neutral">Après le signalement</span> : ''}</td>
            </tr>)}
          </tbody></table></div>}
        </section>

        {detail.gameEvents.length > 0 && <section>
          <h3>Événements liés aux bugs</h3>
          <ol className="event-list">{detail.gameEvents.map((e, index) => <li key={index}><time>{e.time}</time><span><b>{who(e.player, e.color)}</b> — {e.label}</span></li>)}</ol>
        </section>}

        <div className="context-grid">
          <section>
            <h3>Échiquier vu par {report.player}</h3>
            {detail.board ? <><MiniBoard board={detail.board} /><p className="empty-note">Trait aux {detail.board.activePlayer === 'NOIR' ? 'Noirs' : 'Blancs'} · {detail.board.moves.length} coups joués</p></> : <p className="empty-note">Le jeu n’a pas envoyé l’état de l’échiquier.</p>}
          </section>
          <section>
            <h3>Derniers événements de {report.player} ({detail.events.length})</h3>
            {events.length === 0 && <p className="empty-note">Aucun événement transmis avec ce signalement.</p>}
            <ol className="event-list">{events.map((event, index) => <li key={index}><time>{event.time}</time><span>{event.label}</span></li>)}</ol>
          </section>
        </div>

        <QualificationForm report={report} verdict={detail.verdict} target={detail.analysisTarget}
          onSaved={(saved) => { setDetail({ ...detail, report: saved }); onChanged?.() }}
          onDeleted={() => { onChanged?.(); onClose() }} />
      </>}
    </div>
  </div>
}
