import { adminApi } from '../api'
import { useLiveData } from '../hooks'
import type { Report, Scenario } from '../types'
import { PageTitle } from '../components/PageTitle'

/** Pourcentage de signalements par activation, plafonné à 100 (« — » s'il n'y a eu aucune activation). */
const rate = (reports: number, activations: number) => activations === 0 ? '—' : `${Math.min(100, Math.round((reports / activations) * 100))}%`

export default function SynthesisPage() {
  const [scenarios] = useLiveData<Scenario[]>(adminApi.getScenarios, [])
  const [reports] = useLiveData<Report[]>(adminApi.getReports, [])

  const activations = scenarios.reduce((sum, s) => sum + s.activations, 0)
  const linkedReports = scenarios.reduce((sum, s) => sum + s.reports, 0)
  const mostActivated = scenarios.reduce<Scenario | undefined>((best, s) => (s.activations > (best?.activations ?? 0) ? s : best), undefined)
  // Délai moyen entre l'activation d'un scénario et le signalement qui lui est rattaché
  const delays = reports.flatMap((r) => (r.delaySeconds === null ? [] : [r.delaySeconds]))
  const averageDelay = delays.length === 0 ? null : Math.round(delays.reduce((sum, d) => sum + d, 0) / delays.length)
  const formatDelay = (seconds: number) => `${String(Math.floor(seconds / 60)).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')}`

  return <><PageTitle eyebrow="SYNTHÈSE" title="Indicateurs de l’expérimentation" description="Une lecture simple des résultats par scénario, joueur et session." /><div className="synthesis-stats"><div><span>Taux de signalement</span><b>{rate(linkedReports, activations)}</b><small>{linkedReports} signalements rattachés pour {activations} activations</small></div><div><span>Bug le plus activé</span><b>{mostActivated?.name ?? '—'}</b><small>{mostActivated ? `${mostActivated.activations} activations · ${mostActivated.sessions} sessions` : 'Aucune activation pour le moment'}</small></div><div><span>Temps moyen avant déclaration</span><b>{averageDelay === null ? '—' : formatDelay(averageDelay)}</b><small>sur {delays.length} signalements rattachés à un scénario</small></div></div><section className="panel synthesis-table"><h2>Performance par scénario</h2><div className="table-wrap"><table><thead><tr><th>Scénario</th><th>Activations</th><th>Sessions</th><th>Signalements</th><th>Taux</th></tr></thead><tbody>{scenarios.map((s) => <tr key={s.id}><td><b>{s.name}</b><small>{s.category}</small></td><td>{s.activations}</td><td>{s.sessions}</td><td>{s.reports}</td><td><b>{rate(s.reports, s.activations)}</b></td></tr>)}</tbody></table></div></section></>
}
