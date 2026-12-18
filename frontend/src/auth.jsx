import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { api, tokenStore } from './api.js'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [config, setConfig] = useState({ kakaoLogin: false })
  const [ready, setReady] = useState(false)

  useEffect(() => {
    api.config().then(setConfig).catch(() => {})
    if (!tokenStore.get()) {
      setReady(true)
      return
    }
    api.me()
      .then(setUser)
      .catch(() => tokenStore.clear())
      .finally(() => setReady(true))
  }, [])

  const signIn = useCallback(({ token, user }) => {
    tokenStore.set(token)
    setUser(user)
  }, [])

  const signOut = useCallback(async () => {
    await api.logout().catch(() => {})
    tokenStore.clear()
    setUser(null)
  }, [])

  const startKakao = useCallback(async (returnTo) => {
    const redirectUri = `${window.location.origin}/auth/kakao`
    sessionStorage.setItem('moim.returnTo', returnTo ?? window.location.pathname)
    const { url } = await api.kakaoUrl(redirectUri)
    window.location.href = url
  }, [])

  return (
    <AuthContext.Provider value={{ user, setUser, ready, config, signIn, signOut, startKakao }}>
      {children}
    </AuthContext.Provider>
  )
}

export const useAuth = () => useContext(AuthContext)
