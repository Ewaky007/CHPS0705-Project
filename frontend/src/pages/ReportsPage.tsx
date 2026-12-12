import { useState } from 'react'
import { adminApi, colorName, QUALIFICATION_DESCRIPTIONS, QUALIFICATIONS } from '../api'
import { useLiveData } from '../hooks'
import { BugIcon, UsersIcon } from '../icons'
import type { QualificationCode, Report } from '../types'
import { PageTitle } from '../components/PageTitle'
import { ReportContextModal } from '../components/ReportContextModal'

export default function ReportsPage() {
  const [reports, refresh] = useLiveData<Report[]>(adminApi.getReports, [])
  const [status, setStatus] = useState('Toutes')
  const [qualification, setQualification] = useState<QualificationCode | '' | 'AUCUNE'>('')
  const [openedId, setOpenedId] = useState<string | null>(null)
  const [error, setError] = useState('')

  const remove = async (report: Report) => {
    if (!window.confirm(`Supprimer définitivement le signalement ${report.id} ?`)) return
    setError('')
    try {
      await adminApi.deleteReport(report.id)
      refresh()
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Suppression impossible.')
    }
  }
  const filtered = reports.filter((r) => (status === 'Toutes' || r.status === status)
    && (qualification === '' || (qualification === 'AUCUNE' ? r.qualification === null : r.qualification === qualification)))

  return <><PageTitle eyebrow="OBSERVATION · SIGNALEMENTS" title="Signalements reçus" description="Consultez le rapport du bêta-testeur, comparez-le à la partie des deux joueurs, puis classez-le."
    action={<select className="large-select filter-select" value={qualification} onChange={(e) => setQualification(e.target.value as QualificationCode | '' | 'AUCUNE')} aria-label="Filtrer par qualification">
      <option value="">Toutes les qualifications</option>
      <option value="AUCUNE">Pas encore qualifiés</option>
      <optgroup label="Comportement observé">
      {(Object.keys(QUALIFICATIONS) as QualificationCode[]).map((code) => <option key={code} value={code}>{QUALIFICATIONS[code]}</option>)}
      </optgroup>
    </select>} />
    {error && <p className="method-note">{error}</p>}
    <div className="report-tabs">{['Toutes', 'À qualifier', 'En analyse', 'Qualifié'].map((item) => <button className={status === item ? 'selected' : ''} onClick={() => setStatus(item)} key={item}>{item}<span>{item === 'Toutes' ? reports.length : reports.filter((r) => r.status === item).length}</span></button>)}</div>
    <div className="reports-grid">{filtered.map((report) => <article className="panel report-card" key={report.id}>
      <div className="report-top"><span className="report-id">{report.id} · {report.sessionId}</span><span className={`badge ${report.status === 'Qualifié' ? 'green' : report.status === 'En analyse' ? 'blue' : 'orange'}`}>{report.status}</span></div>
      <h2>{report.title}</h2>
      <p>{report.excerpt}</p>
      {report.qualification && <p className="qualification-line"><span className="badge purple-soft" title={QUALIFICATION_DESCRIPTIONS[report.qualification]}>{QUALIFICATIONS[report.qualification]}</span>{report.note && <span className="qualification-note">{report.note}</span>}</p>}
      <div className="report-meta"><span><UsersIcon size={14} /> {report.player}{report.color ? ` (${colorName(report.color)})` : ''}{report.opponent ? ` vs ${report.opponent}` : ''}</span><span><BugIcon size={14} /> {report.scenario}</span></div>
      <div className="report-footer"><span>{report.createdAt}</span><span className="report-actions"><button className="row-link danger-link" onClick={() => void remove(report)}>Supprimer</button><button className="row-link" onClick={() => setOpenedId(report.id)}>Voir le contexte et classer</button></span></div>
    </article>)}</div>
    {filtered.length === 0 && <p className="empty-note">{reports.length === 0 ? 'Aucun signalement reçu pour le moment. Ils apparaissent ici dès que le joueur clique sur « Signaler » dans le jeu.' : 'Aucun signalement ne correspond à ces filtres.'}</p>}
    {openedId && <ReportContextModal reportId={openedId} onClose={() => setOpenedId(null)} onChanged={refresh} />}
  </>
}
