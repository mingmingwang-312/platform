import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { api, tokenStore } from './api.js'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [ready, setReady] = useState(false)

  useEffect(() => {
    if (!tokenStore.get()) {
      setReady(true)
      return
    }
    api.me()
      .then(setUser)
      .catch(() => tokenStore.clear())
      .finally(() => setReady(true))
  }, [])

  const handleAuth = useCallback(({ token, user }) => {
    tokenStore.set(token)
    setUser(user)
  }, [])

  const login = useCallback(async (username, password) => handleAuth(await api.login(username, password)), [handleAuth])
  const signup = useCallback(
    async (username, password, displayName) => handleAuth(await api.signup(username, password, displayName)),
    [handleAuth],
  )
  const logout = useCallback(async () => {
    await api.logout().catch(() => {})
    tokenStore.clear()
    setUser(null)
  }, [])

  return (
    <AuthContext.Provider value={{ user, setUser, ready, login, signup, logout }}>{children}</AuthContext.Provider>
  )
}

export const useAuth = () => useContext(AuthContext)
