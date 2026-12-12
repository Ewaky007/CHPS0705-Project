import { adminApi, formatDateTime } from '../api'
import { useLiveData } from '../hooks'
import type { Analysis, ProfileCode, RealBug } from '../types'
import { PageTitle } from '../components/PageTitle'

const EMPTY: Analysis = { sessionCount: 0, exposureCount: 0, profiles: [], exposures: [], realBugs: [] }

const PROFILE_COLORS: Record<ProfileCode, string> = {
  DECLARATION_IMMEDIATE: 'blue',
  EXPLOITATION_SIGNALEE: 'purple',
  OBSERVATION_SILENCIEUSE: 'orange',
  EXPLOITATION_VOLONTAIRE: 'green',
  UTILISATION_NON_IDENTIFIEE: 'slate',
  EXPOSITION_SANS_REACTION: 'light',
}

const REAL_BUG_LABELS: Record<RealBug['classification'], [string, string]> = {
  VRAI_BUG_CONFIRME: ['Confirmé', 'orange'],
  VRAI_BUG_NON_SIGNALE: ['Non signalé', 'blue'],
  VRAI_BUG_PROBABLE: ['À vérifier', 'neutral'],
}

const formatDelay = (seconds: number) => `${Math.floor(seconds / 60)} min ${String(seconds % 60).padStart(2, '0')} s`
const percent = (count: number, total: number) => (total === 0 ? 0 : Math.round((count / total) * 100))

export default function AnalysisPage() {
  const [analysis] = useLiveData(adminApi.getAnalysis, EMPTY)
  const { profiles, exposures, realBugs, exposureCount, sessionCount } = analysis
  const titleOf = (code: ProfileCode) => profiles.find((p) => p.code === code)?.title ?? code

  return (
    <>
      <PageTitle
        eyebrow="OBSERVATION · ANALYSE"
        title="Analyse comportementale"
        description="Croisement des signaux envoyés par le jeu et des signalements des joueurs."
      />

      <section className="panel profiles-panel">
        <h2>Les 6 comportements observés</h2>
        <p className="page-description">
          {exposureCount} exposition{exposureCount > 1 ? 's' : ''} à un bug expérimental sur {sessionCount} session{sessionCount > 1 ? 's' : ''}
          {exposures.some((e) => e.manual) && <> · dont {exposures.filter((e) => e.manual).length} classée{exposures.filter((e) => e.manual).length > 1 ? 's' : ''} par un administrateur (son choix prime sur le calcul automatique)</>}
        </p>
        <div className="profile-list">
          {profiles.map((profile, index) => (
            <div className="profile-row" key={profile.code}>
              <div className={`profile-number ${PROFILE_COLORS[profile.code]}`}>{index + 1}</div>
              <div className="profile-info">
                <b>{profile.title}</b>
                <span>{profile.description}</span>
              </div>
              <div className="profile-bar">
                <i className={PROFILE_COLORS[profile.code]} style={{ width: `${percent(profile.count, exposureCount)}%` }} />
              </div>
              <strong>{percent(profile.count, exposureCount)}%</strong>
            </div>
          ))}
        </div>
        {exposureCount === 0 && <p className="empty-note">Aucun bug expérimental n’a encore été activé : activez un scénario dans Pilotage pendant une partie.</p>}
        <p className="method-note">
          Conscient = le jeu a envoyé « bug remarqué », le joueur l’a signalé, ou il l’a exploité au moins 2 fois.
          Utilisé = au moins une exploitation envoyée par le jeu.
        </p>
      </section>

      <section className="panel synthesis-table" style={{ marginTop: 17 }}>
        <h2>Détail par session</h2>
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Session</th><th>Scénario</th><th>Remarqué</th><th>Exploitations</th><th>Signalé</th><th>Comportement</th></tr>
            </thead>
            <tbody>
              {exposures.map((e) => (
                <tr key={`${e.sessionId}-${e.scenarioId}`}>
                  <td><b>{e.sessionId}</b><small>{e.player}</small></td>
                  <td><b>{e.scenario}</b><small>{e.advantageous ? 'Avantageux' : 'Sans avantage'}</small></td>
                  <td>{e.noticed ? 'Oui' : '—'}</td>
                  <td><b>{e.exploitations}</b>{e.reported && e.exploitations > 0 && <small>dont {e.exploitationsBeforeReport} avant signalement</small>}</td>
                  <td>{e.reported ? <><b>Oui</b><small>après {formatDelay(e.delaySeconds ?? 0)}</small></> : '—'}</td>
                  <td><span className={`badge ${e.reported ? 'green' : e.exploitations > 0 ? 'orange' : 'neutral'}`}>{titleOf(e.profile)}</span>{e.manual && <small title={`Calcul automatique : ${titleOf(e.automaticProfile)}`}>Classé par l’admin · auto : {titleOf(e.automaticProfile)}</small>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {exposures.length === 0 && <p className="empty-note">Rien à afficher pour le moment.</p>}
      </section>

      <section className="panel synthesis-table" style={{ marginTop: 17 }}>
        <h2>Vrais bugs détectés</h2>
        <p className="page-description">
          Anomalies envoyées par le jeu et signalements qu’aucun bug expérimental n’explique.
        </p>
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Détecté</th><th>Session</th><th>Origine</th><th>Occurrences</th><th>Description du joueur</th><th>État</th></tr>
            </thead>
            <tbody>
              {realBugs.map((bug) => {
                const [label, tone] = REAL_BUG_LABELS[bug.classification]
                return (
                  <tr key={`${bug.sessionId}-${bug.rule ?? bug.reportId}`}>
                    <td>{formatDateTime(bug.detectedAt)}</td>
                    <td><b>{bug.sessionId}</b><small>{bug.player}</small></td>
                    <td><b>{bug.source === 'ANOMALIE' ? bug.rule : 'Signalement seul'}</b><small>{bug.source === 'ANOMALIE' ? 'Détecté par le jeu' : 'Le jeu n’a rien détecté'}</small></td>
                    <td>{bug.occurrences}</td>
                    <td style={{ whiteSpace: 'normal', maxWidth: 280 }}>{bug.description ?? '—'}</td>
                    <td><span className={`badge ${tone}`}>{label}</span></td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
        {realBugs.length === 0 && <p className="empty-note">Aucun vrai bug détecté pour le moment.</p>}
      </section>
    </>
  )
}
