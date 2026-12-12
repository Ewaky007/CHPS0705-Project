import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'

export default function PlayerPage() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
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
      <div className="login-brand"><span className="brand-mark">K</span><div><strong>kapture</strong><small>ESPACE UTILISATEUR</small></div></div>
      <h1>Bonjour {user?.username}</h1>
      <p className="login-intro">Votre compte utilisateur est prêt.</p>
      {user?.playerLinked
        ? <>
          <p className="login-notice">Votre profil joueur est lié (identifiant : <strong>{user.playerId}</strong>). Le navigateur ne peut pas lancer directement une application JavaFX.</p>
          <div className="player-instructions">
            <h2>Lancer le jeu sur un ordinateur équipé de Java 21</h2>
            <p>Depuis la racine du projet, exécutez :</p>
            <pre><code>{`cd sdk; mvn install; cd ..\\jeu; $env:KAPTURE_JOUEUR="${user.playerId}"; $env:KAPTURE_API_URL="http://localhost:8080"; mvn javafx:run`}</code></pre>
          </div>
        </>
        : <p className="login-notice">Aucun profil joueur n’est lié à ce compte. Il peut se connecter à la plateforme, mais ne peut pas encore lancer une partie.</p>}
      {error && <p className="login-error" role="alert">{error}</p>}
      <button className="button secondary" type="button" onClick={signOut} disabled={loggingOut}>
        {loggingOut ? 'Déconnexion…' : 'Se déconnecter'}
      </button>
    </section>
  </main>
}
