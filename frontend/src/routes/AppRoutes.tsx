import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { AdminLayout } from '../components/AdminLayout'
import AnalysisPage from '../pages/AnalysisPage'
import DashboardPage from '../pages/DashboardPage'
import JournalPage from '../pages/JournalPage'
import PilotagePage from '../pages/PilotagePage'
import ReportsPage from '../pages/ReportsPage'
import SessionsPage from '../pages/SessionsPage'
import SynthesisPage from '../pages/SynthesisPage'
import LoginPage from '../pages/LoginPage'
import RegisterUserPage from '../pages/RegisterUserPage'
import PlayerPage from '../pages/PlayerPage'

export default function AppRoutes() {
  const { user, loading } = useAuth()
  if (loading) return <main className="auth-loading">Vérification de la session…</main>
  const home = user?.role === 'ADMIN' ? '/admin' : user ? '/joueur' : '/login'
  return <Routes>
    <Route path="/login" element={user ? <Navigate to={home} replace /> : <LoginPage />} />
    <Route path="/inscription" element={user ? <Navigate to={home} replace /> : <RegisterUserPage />} />
    <Route path="/admin" element={user?.role === 'ADMIN' ? <AdminLayout /> : <Navigate to={home} replace />}>
      <Route index element={<DashboardPage />} />
      <Route path="pilotage" element={<PilotagePage />} />
      <Route path="sessions" element={<SessionsPage />} />
      <Route path="signalements" element={<ReportsPage />} />
      <Route path="analyse" element={<AnalysisPage />} />
      <Route path="synthese" element={<SynthesisPage />} />
      <Route path="journal" element={<JournalPage />} />
    </Route>
    <Route path="/joueur" element={user?.role === 'PLAYER' ? <PlayerPage /> : <Navigate to={home} replace />} />
    <Route path="*" element={<Navigate to={home} replace />} />
  </Routes>
}
