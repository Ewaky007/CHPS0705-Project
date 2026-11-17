import { useState } from 'react'
import { adminApi } from '../api'
import { useLiveData } from '../hooks'
import { BugIcon, UsersIcon } from '../icons'
import type { Report } from '../types'
import { PageTitle } from '../components/PageTitle'
import { ReportContextModal } from '../components/ReportContextModal'

export default function ReportsPage() {
  const [reports] = useLiveData<Report[]>(adminApi.getReports, [])
  const [status, setStatus] = useState('Toutes')
  const [openedId, setOpenedId] = useState<string | null>(null)
  const filtered = reports.filter((r) => status === 'Toutes' || r.status === status)
  return <><PageTitle eyebrow="OBSERVATION · SIGNALEMENTS" title="Signalements reçus" description="Consultez le rapport du bêta-testeur et rapprochez-le des événements de sa session." /><div className="report-tabs">{['Toutes', 'À qualifier', 'En analyse', 'Qualifié'].map((item) => <button className={status === item ? 'selected' : ''} onClick={() => setStatus(item)} key={item}>{item}<span>{item === 'Toutes' ? reports.length : reports.filter((r) => r.status === item).length}</span></button>)}</div><div className="reports-grid">{filtered.map((report) => <article className="panel report-card" key={report.id}><div className="report-top"><span className="report-id">{report.id} · {report.sessionId}</span><span className={`badge ${report.status === 'Qualifié' ? 'green' : report.status === 'En analyse' ? 'blue' : 'orange'}`}>{report.status}</span></div><h2>{report.title}</h2><p>{report.excerpt}</p><div className="report-meta"><span><UsersIcon size={14} /> {report.player}</span><span><BugIcon size={14} /> {report.scenario}</span></div><div className="report-footer"><span>{report.createdAt}</span><button className="row-link" onClick={() => setOpenedId(report.id)}>Voir le contexte</button></div></article>)}</div>{filtered.length === 0 && <p className="empty-note">{reports.length === 0 ? 'Aucun signalement reçu pour le moment. Ils apparaissent ici dès que le joueur clique sur « Signaler » dans le jeu.' : 'Aucun signalement dans cette catégorie.'}</p>}{openedId && <ReportContextModal reportId={openedId} onClose={() => setOpenedId(null)} />}</>
}
