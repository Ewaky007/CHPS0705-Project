import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ApiError } from '../api'
import { useAuth } from '../auth/AuthContext'

export default function RegisterUserPage() {
  const { registerUser } = useAuth()
  const navigate = useNavigate()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [confirmation, setConfirmation] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    if (password !== confirmation) {
      setError('Les mots de passe ne correspondent pas.')
      return
    }

    setSubmitting(true)
    try {
      await registerUser(username.trim(), password)
      navigate('/joueur', { replace: true })
    } catch (reason) {
      setError(reason instanceof ApiError
        ? reason.message
        : reason instanceof Error ? reason.message : 'La création du compte a échoué.')
    } finally {
      setSubmitting(false)
    }
  }

  return <main className="login-page">
    <section className="login-card">
      <div className="login-brand"><span className="brand-mark">K</span><div><strong>kapture</strong><small>COMPTE UTILISATEUR</small></div></div>
      <h1>Créer un compte utilisateur</h1>
      <p className="login-intro">Le compte sera créé avec le rôle user. Un profil joueur peut être associé séparément.</p>
      <p className="login-notice">Démo locale uniquement : choisissez un mot de passe de 12 caractères minimum et ne réutilisez pas un mot de passe personnel.</p>
      {error && <p className="login-error" role="alert">{error}</p>}
      <form onSubmit={submit}>
        <label htmlFor="username">Identifiant</label>
        <input id="username" name="username" autoComplete="username" required maxLength={100} value={username} onChange={(event) => setUsername(event.target.value)} />
        <label htmlFor="password">Mot de passe (12 caractères minimum)</label>
        <input id="password" name="password" type="password" autoComplete="new-password" minLength={12} required value={password} onChange={(event) => setPassword(event.target.value)} />
        <label htmlFor="password-confirm">Confirmer le mot de passe</label>
        <input id="password-confirm" name="passwordConfirmation" type="password" autoComplete="new-password" minLength={12} required value={confirmation} onChange={(event) => setConfirmation(event.target.value)} />
        <button className="button primary wide login-submit" type="submit" disabled={submitting}>
          {submitting ? 'Création…' : 'Créer mon compte'}
        </button>
      </form>
      <p className="login-footnote"><Link to="/login">Retour à la connexion</Link></p>
    </section>
  </main>
}
