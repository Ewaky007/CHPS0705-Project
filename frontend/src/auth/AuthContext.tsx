import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'
import { ApiError, authApi, type AuthenticatedUser } from '../api'

interface AuthContextValue {
  user: AuthenticatedUser | null
  loading: boolean
  login: (username: string, password: string) => Promise<AuthenticatedUser>
  registerUser: (username: string, password: string) => Promise<AuthenticatedUser>
  registerPlayer: (playerId: string, email: string, password: string) => Promise<AuthenticatedUser>
  logout: () => Promise<void>
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthenticatedUser | null>(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let active = true
    const onUnauthorized = () => setUser(null)
    window.addEventListener('kapture:unauthorized', onUnauthorized)
    authApi.me()
      .then((current) => { if (active) setUser(current) })
      .catch((error: unknown) => {
        if (active && (!(error instanceof ApiError) || error.status !== 401)) setUser(null)
      })
      .finally(() => { if (active) setLoading(false) })
    return () => {
      active = false
      window.removeEventListener('kapture:unauthorized', onUnauthorized)
    }
  }, [])

  async function login(username: string, password: string) {
    const authenticated = await authApi.login(username, password)
    setUser(authenticated)
    return authenticated
  }

  async function registerUser(username: string, password: string) {
    const authenticated = await authApi.registerUser(username, password)
    setUser(authenticated)
    return authenticated
  }

  async function registerPlayer(playerId: string, email: string, password: string) {
    const authenticated = await authApi.registerPlayer(playerId, email, password)
    setUser(authenticated)
    return authenticated
  }

  async function logout() {
    await authApi.logout()
    setUser(null)
  }

  return <AuthContext.Provider value={{ user, loading, login, registerUser, registerPlayer, logout }}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth doit être utilisé dans AuthProvider')
  return context
}
