import { useEffect, useState } from 'react'
import { adminApi } from '../api'
import type { BoardState, ReportDetail } from '../types'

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

/** Fenêtre « Voir le contexte » : tout ce que le jeu a envoyé avec le signalement. */
export function ReportContextModal({ reportId, onClose }: { reportId: string; onClose: () => void }) {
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
  // Les événements affichés sont ceux qui précèdent le signalement, du plus récent au plus ancien.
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
        <div className="modal-summary">
          <span>Joueur</span><b>{report.player}</b>
          <span>Session</span><b>{report.sessionId}</b>
          <span>Scénario rattaché</span><b>{report.scenario}</b>
          <span>Catégorie</span><b>{report.category}</b>
          <span>Reçu</span><b>{report.createdAt}</b>
          <span>Délai depuis l’activation</span><b>{report.delaySeconds === null ? '—' : formatDelay(report.delaySeconds)}</b>
        </div>
        <div className="context-grid">
          <section>
            <h3>Échiquier au moment du signalement</h3>
            {detail.board ? <><MiniBoard board={detail.board} /><p className="empty-note">Trait aux {detail.board.activePlayer === 'NOIR' ? 'Noirs' : 'Blancs'} · {detail.board.moves.length} coups joués</p></> : <p className="empty-note">Le jeu n’a pas envoyé l’état de l’échiquier.</p>}
          </section>
          <section>
            <h3>Derniers événements ({detail.events.length})</h3>
            {events.length === 0 && <p className="empty-note">Aucun événement transmis avec ce signalement.</p>}
            <ol className="event-list">{events.map((event, index) => <li key={index}><time>{event.time}</time><span>{event.label}</span></li>)}</ol>
          </section>
        </div>
      </>}
    </div>
  </div>
}
