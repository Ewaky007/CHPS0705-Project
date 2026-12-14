import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { playerApi, type RankingRow } from '../api'
import { useLiveData } from '../hooks'
import { useAuth } from '../auth/AuthContext'

type Tab = 'jouer' | 'classement'

/** Onglet « Jouer » : un bouton lance le jeu, déjà connecté, en attente d'un adversaire. */
function PlayTab({ username }: { username: string }) {
  const [launching, setLaunching] = useState(false)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')

  async function launch() {
    setLaunching(true)
    setMessage('')
    setError('')
    try {
      setMessage(await playerApi.launchGame())
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'Le jeu n’a pas pu être lancé.')
    } finally {
      // évite les doubles clics pendant que la fenêtre du jeu s'ouvre
      window.setTimeout(() => setLaunching(false), 4000)
    }
  }

  return <div className="player-tab-panel">
    <div className="play-launch">
      <button className="button primary play-button" type="button" onClick={() => void launch()} disabled={launching}>
        {launching ? 'Ouverture du jeu…' : 'Lancer une partie'}
      </button>
      <p className="login-intro">La fenêtre du jeu s’ouvre sur cet ordinateur, déjà connectée en tant que <strong>{username}</strong>. La partie démarre dès qu’un second joueur lance la sienne.</p>
    </div>
    {message && <p className="play-success" role="status">{message} Patientez quelques secondes : la première ouverture peut prendre jusqu’à une minute.</p>}
    {error && <p className="login-error" role="alert">{error}</p>}
    <details className="player-instructions">
      <summary>Lancer le jeu à la main</summary>
      <p>Depuis la racine du projet :</p>
      <pre><code>{'cd sdk && mvn install\ncd ../jeu && mvn javafx:run'}</code></pre>
      <p>Connectez-vous ensuite dans le jeu avec votre identifiant et votre mot de passe.</p>
    </details>
  </div>
}

/** Onglet « Classement » : mis à jour toutes les 4 secondes, la ligne du joueur connecté en avant. */
function RankingTab({ playerId }: { playerId: string | null }) {
  const [rows] = useLiveData<RankingRow[]>(playerApi.getRanking, [])
  return <div className="player-tab-panel">
    <p className="ranking-rule">1 point par victoire (échec et mat ou abandon de l’adversaire) · 0 point pour un match nul ou une défaite.</p>
    <div className="table-wrap"><table className="ranking-table"><thead><tr><th>Rang</th><th>Joueur</th><th>Parties</th><th>Victoires</th><th>Nuls</th><th>Défaites</th><th>Points</th></tr></thead><tbody>
      {rows.length === 0 && <tr><td colSpan={7} className="ranking-empty">Aucune partie terminée pour le moment.</td></tr>}
      {rows.map((r) => <tr key={r.playerId} className={r.playerId === playerId ? 'ranking-me' : ''}>
        <td><b>{r.rank}</b></td><td>{r.player}{r.playerId === playerId ? ' (vous)' : ''}</td><td>{r.games}</td><td>{r.wins}</td><td>{r.draws}</td><td>{r.losses}</td><td><b>{r.points}</b></td>
      </tr>)}
    </tbody></table></div>
  </div>
}

export default function PlayerPage() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const [tab, setTab] = useState<Tab>('jouer')
  const [error, setError] = useState('')
  const [loggingOut, setLoggingOut] = useState(false)

  async function signOut() {
    setError('')
    setLoggingOut(true)
    try {
      await logout()
      navigate('/login', { replace: true })
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'La déconnexion a échoué.')
    } finally {
      setLoggingOut(false)
    }
  }

  return <main className="player-page">
    <section className="player-card">
      <div className="login-brand"><span className="brand-mark">K</span><div><strong>kapture</strong><small>ESPACE JOUEUR</small></div></div>
      <h1>Bonjour {user?.username}</h1>
      {user?.playerLinked
        ? <>
          <div className="player-tabs" role="tablist">
            <button role="tab" aria-selected={tab === 'jouer'} className={tab === 'jouer' ? 'selected' : ''} onClick={() => setTab('jouer')}>Jouer</button>
            <button role="tab" aria-selected={tab === 'classement'} className={tab === 'classement' ? 'selected' : ''} onClick={() => setTab('classement')}>Classement</button>
          </div>
          {tab === 'jouer' ? <PlayTab username={user.username} /> : <RankingTab playerId={user.playerId ?? null} />}
        </>
        : <p className="login-notice">Aucun profil joueur n’est lié à ce compte. Il peut se connecter à la plateforme, mais ne peut pas encore lancer une partie.</p>}
      {error && <p className="login-error" role="alert">{error}</p>}
      <button className="button secondary" type="button" onClick={signOut} disabled={loggingOut}>
        {loggingOut ? 'Déconnexion…' : 'Se déconnecter'}
      </button>
    </section>
  </main>
}
