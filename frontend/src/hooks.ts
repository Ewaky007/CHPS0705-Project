import { useCallback, useEffect, useRef, useState } from 'react'

/**
 * Charge une donnée depuis l'API puis la recharge régulièrement, pour que l'interface suive
 * en direct ce qui se passe dans le jeu (nouvelle session, signalement, etc.).
 * En cas d'erreur, la dernière valeur connue est conservée ; le bandeau d'AdminLayout
 * prévient si l'API ne répond plus.
 *
 * @returns la donnée et une fonction pour forcer un rechargement immédiat
 */
export function useLiveData<T>(load: () => Promise<T>, initial: T, intervalMs = 4000): [T, () => void] {
  const [data, setData] = useState<T>(initial)
  const loadRef = useRef(load)
  loadRef.current = load

  const refresh = useCallback(() => {
    loadRef.current().then(setData).catch(() => undefined)
  }, [])

  useEffect(() => {
    refresh()
    const timer = window.setInterval(refresh, intervalMs)
    return () => window.clearInterval(timer)
  }, [refresh, intervalMs])

  return [data, refresh]
}
