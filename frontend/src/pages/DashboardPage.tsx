import { Link } from 'react-router-dom'
import { adminApi } from '../api'
import { useLiveData } from '../hooks'
import { BugIcon, ChartIcon, FlagIcon, PlayIcon, UsersIcon } from '../icons'
import type { Activity, Report, Scenario, Session } from '../types'
import { PageTitle } from '../components/PageTitle'

function Stat({ label, value, detail, icon: Icon, tone }: { label: string; value: string; detail: string; icon: typeof UsersIcon; tone: string }) {
  return <div className="stat-card"><div className={`stat-icon ${tone}`}><Icon size={20} /></div><div><span>{label}</span><strong>{value}</strong><small>{detail}</small></div></div>
}

const DAY = 24 * 60 * 60 * 1000
const CHART_WIDTH = 680
const CHART_HEIGHT = 190

/** Les 7 derniers jours (aujourd'hui en dernier), avec le nombre de sessions et de signalements de chacun. */
function lastSevenDays(sessions: Session[], reports: Report[]) {
  const now = new Date()
  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime()
  return Array.from({ length: 7 }, (_, index) => {
    const start = today - (6 - index) * DAY
    const inDay = (ms: number) => ms >= start && ms < start + DAY
    return {
      label: new Date(start).toLocaleDateString('fr-FR', { weekday: 'short' }),
      sessions: sessions.filter((s) => inDay(s.startedAtMs)).length,
      reports: reports.filter((r) => inDay(r.createdAtMs)).length,
    }
  })
}

/** Coordonnées SVG d'une courbe : une valeur par jour, `max` en haut du graphique. */
const toPoints = (values: number[], max: number) => values.map((value, index) => `${(index * CHART_WIDTH) / 6},${CHART_HEIGHT - 8 - (value / max) * (CHART_HEIGHT - 16)}`).join(' ')

export default function DashboardPage() {
  const [sessions] = useLiveData<Session[]>(adminApi.getSessions, [])
  const [reports] = useLiveData<Report[]>(adminApi.getReports, [])
  const [scenarios] = useLiveData<Scenario[]>(adminApi.getScenarios, [])
  const [activities] = useLiveData<Activity[]>(adminApi.getActivities, [])

  const count = (value: number) => String(value).padStart(2, '0')
  const days = lastSevenDays(sessions, reports)
  // Haut de l'échelle : multiple de 4 pour obtenir cinq graduations entières
  const max = Math.max(4, Math.ceil(Math.max(...days.map((d) => Math.max(d.sessions, d.reports))) / 4) * 4)

  return <><PageTitle eyebrow="VUE D’ENSEMBLE" title="Bonjour Jessica 👋" description="Voici l’état de votre expérimentation aujourd’hui." action={<Link className="button primary" to="/admin/pilotage"><PlayIcon size={16} /> Piloter un scénario</Link>} /><div className="stat-grid"><Stat label="Sessions actives" value={count(sessions.filter((s) => s.status === 'En cours').length)} detail={`sur ${sessions.length} sessions`} tone="blue" icon={UsersIcon} /><Stat label="Scénarios actifs" value={count(scenarios.filter((s) => s.active).length)} detail={`sur ${scenarios.length} scénarios`} tone="purple" icon={BugIcon} /><Stat label="Signalements à traiter" value={count(reports.filter((r) => r.status !== 'Qualifié').length)} detail={`sur ${reports.length} signalements`} tone="orange" icon={FlagIcon} /><Stat label="Événements collectés" value={String(sessions.reduce((sum, s) => sum + s.events, 0))} detail="toutes sessions confondues" tone="green" icon={ChartIcon} /></div><div className="dashboard-grid"><section className="panel chart-panel"><div className="panel-heading"><div><h2>Activité des sessions</h2><p>Sessions et signalements sur les 7 derniers jours</p></div><div className="chart-legend"><span><i className="legend-blue" /> Sessions</span><span><i className="legend-orange" /> Signalements</span></div></div><div className="fake-chart"><div className="chart-y">{[4, 3, 2, 1, 0].map((step) => <span key={step}>{(max / 4) * step}</span>)}</div><div className="chart-area"><div className="grid-lines" /><svg viewBox={`0 0 ${CHART_WIDTH} ${CHART_HEIGHT}`} preserveAspectRatio="none" aria-label="Sessions et signalements par jour"><polyline points={toPoints(days.map((d) => d.reports), max)} fill="none" stroke="#f3a03b" strokeWidth="2" vectorEffect="non-scaling-stroke" /><polyline points={toPoints(days.map((d) => d.sessions), max)} fill="none" stroke="#4b65e8" strokeWidth="3" vectorEffect="non-scaling-stroke" /></svg><div className="chart-x">{days.map((d, index) => <span key={index}>{d.label}</span>)}</div></div></div></section><section className="panel activity-panel"><div className="panel-heading"><div><h2>Activité récente</h2><p>Dernières actions de l’expérimentation</p></div><Link className="text-button" to="/admin/journal">Tout voir</Link></div><div className="activity-list">{activities.length === 0 && <p className="empty-note">Aucune activité pour le moment.</p>}{activities.slice(0, 5).map((activity, index) => <div className="activity-item" key={`${activity.timestamp}-${index}`}><span className={`activity-dot ${activity.tone}`} /><div><b>{activity.title}</b><p>{activity.detail}</p></div><time>{activity.time}</time></div>)}</div></section></div></>
}
