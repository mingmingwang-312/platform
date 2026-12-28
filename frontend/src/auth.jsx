import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { api, tokenStore } from './api.js'
import { forgetPush, syncPush } from './push.js'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [config, setConfig] = useState({ kakaoLogin: false })
  const [ready, setReady] = useState(false)

  useEffect(() => {
    // 서버가 잠들었다 깨거나 재배포 중이면 첫 요청이 실패할 수 있어서, 성공할 때까지 간격을 늘려 가며 다시 묻는다.
    let stopped = false
    let timer
    const loadConfig = (wait = 2000) => {
      api.config().then((c) => { if (!stopped) setConfig(c) }).catch(() => {
        if (!stopped) timer = setTimeout(() => loadConfig(Math.min(wait * 2, 30000)), wait)
      })
    }
    loadConfig()
    return () => { stopped = true; clearTimeout(timer) }
  }, [])

  useEffect(() => {
    // 다른 브라우저(카카오톡 → 휴대폰 브라우저, Safari → 홈 화면 앱)에서 넘어온 경우 로그인을 이어받는다.
    // 이미 로그인돼 있으면 주소의 코드는 그대로 둔다(아이폰에서 홈 화면에 추가할 때 이 주소가 쓰인다).
    const params = new URLSearchParams(window.location.search)
    const handoff = params.get('handoff')
    if (handoff && !tokenStore.get()) {
      params.delete('handoff')
      const rest = params.toString()
      window.history.replaceState(null, '', window.location.pathname + (rest ? `?${rest}` : '') + window.location.hash)
      api.useHandoff(handoff)
        .then(({ token, user }) => { tokenStore.set(token); setUser(user) })
        .catch(() => {})
        .finally(() => setReady(true))
      return
    }
    if (!tokenStore.get()) {
      setReady(true)
      return
    }
    // 로그인 정보가 정말 무효(401)일 때만 지운다. 서버가 잠시 안 될 때(잠에서 깨는 중, 재배포 중)는
    // 지우지 않고 다시 시도한다. 지워 버리면 게스트는 내 모임을 잃는다.
    let stopped = false
    let timer
    const loadMe = (wait = 2000) => {
      api.me()
        .then((u) => { if (!stopped) { setUser(u); setReady(true) } })
        .catch((e) => {
          if (stopped) return
          if (e.status === 401) {
            tokenStore.clear()
            setReady(true)
          } else {
            timer = setTimeout(() => loadMe(Math.min(wait * 2, 15000)), wait)
          }
        })
    }
    loadMe()
    return () => { stopped = true; clearTimeout(timer) }
  }, [])

  // 알림이 켜진 기기면 지금 로그인한 사람으로 구독을 맞춰 둔다.
  useEffect(() => {
    if (user) syncPush()
  }, [user?.id])

  const signIn = useCallback(({ token, user }) => {
    tokenStore.set(token)
    setUser(user)
  }, [])

  /** 이 기기에 남은 로그인 정보와 알림 구독을 지운다. */
  const clearSession = useCallback(async () => {
    await forgetPush()
    tokenStore.clear()
    setUser(null)
  }, [])

  const signOut = useCallback(async () => {
    await forgetPush()
    await api.logout().catch(() => {})
    tokenStore.clear()
    setUser(null)
  }, [])

  // 카카오로 로그인한 사람이 탈퇴할 때: 카카오에서 본인을 확인하고 돌아와 KakaoCallbackPage가 탈퇴를 마친다.
  const startKakaoLeave = useCallback(async () => {
    const { url } = await api.kakaoUrl(`${window.location.origin}/auth/kakao`)
    sessionStorage.setItem('moim.returnTo', '/me/leave')
    sessionStorage.setItem('moim.kakaoFor', 'leave')
    window.location.href = url
  }, [])

  const startKakao = useCallback(async (returnTo) => {
    const redirectUri = `${window.location.origin}/auth/kakao`
    sessionStorage.setItem('moim.returnTo', returnTo ?? window.location.pathname)
    sessionStorage.removeItem('moim.kakaoFor')
    const { url } = await api.kakaoUrl(redirectUri)
    window.location.href = url
  }, [])

  // 카카오톡 메시지를 켤 때: 친구 목록·메시지 전송 동의를 추가로 받고 원래 화면으로 돌아온다. 주소를 미리 받아 뒀으면 바로 넘어간다.
  const startKakaoMessage = useCallback(async (returnTo, readyUrl) => {
    const url = readyUrl ?? (await api.kakaoMessageUrl(`${window.location.origin}/auth/kakao`)).url
    sessionStorage.setItem('moim.returnTo', returnTo)
    sessionStorage.setItem('moim.kakaoFor', 'message')
    window.location.href = url
  }, [])

  return (
    <AuthContext.Provider value={{ user, setUser, ready, config, signIn, signOut, clearSession, startKakao, startKakaoMessage, startKakaoLeave }}>
      {children}
    </AuthContext.Provider>
  )
}

export const useAuth = () => useContext(AuthContext)
