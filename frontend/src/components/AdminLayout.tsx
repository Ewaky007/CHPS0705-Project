import { useState } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router-dom'
import { adminApi } from '../api'
import { useAuth } from '../auth/AuthContext'
import { useLiveData } from '../hooks'
import { BellIcon, BookIcon, BugIcon, ChartIcon, ChevronIcon, FlagIcon, GridIcon, SearchIcon, SettingsIcon, UsersIcon } from '../icons'

const links = [
  { to: '/admin', label: 'Tableau de bord', icon: GridIcon, end: true },
  { to: '/admin/pilotage', label: 'Pilotage expérimental', icon: BugIcon },
  { to: '/admin/sessions', label: 'Sessions', icon: UsersIcon },
  { to: '/admin/signalements', label: 'Signalements', icon: FlagIcon, showPending: true },
  { to: '/admin/analyse', label: 'Analyse comportementale', icon: ChartIcon },
  { to: '/admin/synthese', label: 'Synthèse', icon: BookIcon },
]

export function AdminLayout() {
  const { user, logout } = useAuth()
  const location = useLocation()
  const current = links.find((link) => link.end ? location.pathname === link.to : location.pathname.startsWith(link.to))
  const title = current?.label ?? 'Journal d’activité'
  // État de l'API et nombre de signalements à qualifier, rechargés régulièrement
  const [online] = useLiveData(adminApi.isOnline, true)
  const [reports] = useLiveData(adminApi.getReports, [])
  const [logoutError, setLogoutError] = useState('')
  const pending = reports.filter((r) => r.status === 'À qualifier').length
  const handleLogout = () => {
    setLogoutError('')
    logout().catch(() => setLogoutError('Déconnexion impossible. Réessayez.'))
  }
  return <div className="app-shell">
    <aside className="sidebar">
      <div className="brand"><div className="brand-mark">K</div><div><strong>kapture</strong><span>ADMINISTRATION</span></div></div>
      <div className="workspace-switch"><span className="workspace-dot" /><span><small>ESPACE DE TRAVAIL</small><b>Proof of Concept</b></span><ChevronIcon size={16} /></div>
      <nav className="main-nav" aria-label="Navigation administrateur">
        <p className="nav-heading">PILOTAGE</p>
        {links.slice(0, 2).map(({ to, label, icon: Icon, end }) => <NavLink className="nav-item" to={to} end={end} key={to}><Icon size={19} /><span>{label}</span>{to.endsWith('pilotage') && <i className="nav-dot" />}</NavLink>)}
        <p className="nav-heading">OBSERVATION</p>
        {links.slice(2).map(({ to, label, icon: Icon, showPending }) => <NavLink className="nav-item" to={to} key={to}><Icon size={19} /><span>{label}</span>{showPending && pending > 0 && <em>{pending}</em>}</NavLink>)}
      </nav>
      <div className="sidebar-bottom"><NavLink className="nav-item" to="/admin/journal"><BookIcon size={19} /><span>Journal d’activité</span></NavLink><button className="nav-item"><SettingsIcon size={19} /><span>Paramètres</span></button><button className="user-card logout-button" onClick={handleLogout} aria-label="Se déconnecter"><div className="avatar">{user?.username.slice(0, 2).toUpperCase()}</div><span><b>{user?.username}</b><small>Administrateur · Déconnexion</small></span><ChevronIcon size={15} /></button>{logoutError && <p className="logout-error" role="alert">{logoutError}</p>}</div>
    </aside>
    <main className="main-content">
      <header className="topbar"><div className="breadcrumbs"><span>Administration</span><ChevronIcon size={14} /><b>{title}</b></div><div className="top-actions"><div className="global-search"><SearchIcon size={17} /><input placeholder="Rechercher..." aria-label="Rechercher" /></div><button className="icon-button notification" aria-label="Notifications"><BellIcon size={19} /><i /></button><button className="top-avatar logout-top" onClick={handleLogout} aria-label="Se déconnecter">{user?.username.slice(0, 2).toUpperCase()}</button></div></header>
      {!online && <div className="api-banner"><b>API Kapture injoignable.</b> Les données affichées ne sont pas à jour. Démarrez l’API (dossier kapture-api, port 8080) : la page se reconnecte toute seule.</div>}
      <div className="page-content"><Outlet /></div>
    </main>
  </div>
}
