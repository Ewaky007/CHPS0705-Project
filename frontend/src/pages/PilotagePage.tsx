import { useState } from 'react'
import { adminApi } from '../api'
import { useLiveData } from '../hooks'
import { BugIcon, PauseIcon, PlayIcon } from '../icons'
import type { Scenario, Session } from '../types'
import { PageTitle } from '../components/PageTitle'

export default function PilotagePage() {
  const [scenarios, refreshScenarios] = useLiveData<Scenario[]>(adminApi.getScenarios, [])
  const [sessions, refreshSessions] = useLiveData<Session[]>(adminApi.getSessions, [])
  const [scenarioId, setScenarioId] = useState('')
  const [sessionId, setSessionId] = useState('')
  const [message, setMessage] = useState('')

  // Seules les sessions non terminées peuvent recevoir un scénario.
  const openSessions = sessions.filter((s) => s.status !== 'Terminée')
  // Tant que l'administrateur n'a rien choisi, le premier élément de chaque liste est sélectionné.
  const scenario = scenarios.find((s) => s.id === scenarioId) ?? scenarios[0]
  const session = openSessions.find((s) => s.id === sessionId) ?? openSessions[0]
  const activeCommands = scenarios.flatMap((s) => s.activeSessions.map((target) => ({ scenario: s, target })))

  const execute = async (activate: boolean) => {
    if (!scenario) { setMessage('Aucun scénario disponible.'); return }
    if (!session) { setMessage('Aucune session en cours : lancez le jeu pour en démarrer une.'); return }
    try {
      if (activate) await adminApi.activateScenario(scenario.id, session.id)
      else await adminApi.deactivateScenario(scenario.id, session.id)
      setMessage(`${scenario.name} ${activate ? 'activé' : 'désactivé'} sur la session ${session.id}.`)
    } catch (error) {
      setMessage(error instanceof Error ? error.message : 'La commande a échoué.')
    }
    refreshScenarios()
    refreshSessions()
  }

  return <><PageTitle eyebrow="PILOTAGE EXPÉRIMENTAL" title="Déclencher un scénario" description="Sélectionnez un bug contrôlé et une session cible. Chaque activation est horodatée et traçable." /><div className="pilotage-layout"><section className="panel control-panel"><h2>Nouvelle commande</h2><p className="page-description">Le scénario sera transmis au jeu via l’API.</p><label className="field-label" htmlFor="scenario">Scénario expérimental</label><select id="scenario" className="large-select" value={scenario?.id ?? ''} onChange={(e) => setScenarioId(e.target.value)}>{scenarios.map((s) => <option value={s.id} key={s.id}>{s.name} · {s.id}</option>)}</select>{scenario && <div className="scenario-detail"><div className="bug-large-icon"><BugIcon size={25} /></div><div><b>{scenario.name}</b><p>{scenario.description}</p><span className={`severity ${scenario.severity.toLowerCase()}`}>{scenario.severity} · {scenario.category}</span></div></div>}<label className="field-label" htmlFor="session">Session cible</label><select id="session" className="large-select" value={session?.id ?? ''} onChange={(e) => setSessionId(e.target.value)} disabled={openSessions.length === 0}>{openSessions.length === 0 && <option value="">Aucune session en cours</option>}{openSessions.map((s) => <option value={s.id} key={s.id}>{s.id} · {s.player}</option>)}</select><div className="control-actions"><button className="button primary wide" onClick={() => void execute(true)}><PlayIcon size={17} /> Activer le scénario</button><button className="button outline wide" onClick={() => void execute(false)}><PauseIcon size={17} /> Désactiver</button></div>{message && <p className="method-note">{message}</p>}</section><section className="panel active-panel"><h2>Scénarios en cours</h2>{activeCommands.length === 0 && <p className="empty-note">Aucun scénario actif pour le moment.</p>}{activeCommands.map(({ scenario: s, target }) => <div className="active-scenario" key={`${s.id}-${target}`}><div className="live-bug"><BugIcon size={20} /></div><div className="active-info"><b>{s.name}</b><span>{s.id} · Session {target}</span></div><span className="badge green">Actif</span></div>)}<div className="trace-box"><div className="trace-icon">✓</div><div><b>Les commandes sont journalisées</b><p>Identité administrateur, scénario, session et horodatage sont conservés avec chaque action.</p></div></div></section></div></>
}
