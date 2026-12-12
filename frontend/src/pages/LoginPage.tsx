import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ApiError, authApi } from '../api'
import { useAuth } from '../auth/AuthContext'

export default function LoginPage() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [configured, setConfigured] = useState<boolean | null>(null)
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    authApi.status().then((status) => setConfigured(status.configured)).catch(() => setConfigured(null))
  }, [])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setSubmitting(true)
    try {
      const authenticated = await login(username, password)
      navigate(authenticated.role === 'ADMIN' ? '/admin' : '/joueur', { replace: true })
    } catch (reason) {
      setError(reason instanceof ApiError && reason.status === 401
        ? 'Identifiant ou mot de passe incorrect.'
        : reason instanceof Error ? reason.message : 'La connexion a échoué.')
    } finally {
      setSubmitting(false)
    }
  }

  return <main className="login-page">
    <section className="login-card">
      <div className="login-brand"><span className="brand-mark">K</span><div><strong>kapture</strong><small>ADMINISTRATION</small></div></div>
      <h1>Connexion</h1>
      <p className="login-intro">Connectez-vous en tant qu’administrateur ou joueur avec vos identifiants.</p>
      {configured === false && <p className="login-notice">Aucun compte administrateur n’est configuré. Un joueur peut néanmoins créer son accès.</p>}
      {error && <p className="login-error" role="alert">{error}</p>}
      <form onSubmit={submit}>
        <label htmlFor="username">Identifiant</label>
        <input id="username" name="username" autoComplete="username" required value={username} onChange={(event) => setUsername(event.target.value)} />
        <label htmlFor="password">Mot de passe</label>
        <input id="password" name="password" type="password" autoComplete="current-password" required value={password} onChange={(event) => setPassword(event.target.value)} />
        <button className="button primary wide login-submit" type="submit" disabled={submitting}>
          {submitting ? 'Connexion…' : 'Se connecter'}
        </button>
      </form>
      <p className="login-footnote">Pas encore de compte ? <Link to="/inscription">Créer un compte utilisateur</Link></p>
    </section>
  </main>
}
