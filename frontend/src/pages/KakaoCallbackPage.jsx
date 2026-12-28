import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { useToast } from '../components/Toast.jsx'

export default function KakaoCallbackPage() {
  const { signIn, clearSession } = useAuth()
  const toast = useToast()
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const done = useRef(false)

  useEffect(() => {
    if (done.current) return
    done.current = true
    const code = new URLSearchParams(window.location.search).get('code')
    const returnTo = sessionStorage.getItem('moim.returnTo') || '/'
    const kakaoFor = sessionStorage.getItem('moim.kakaoFor')
    sessionStorage.removeItem('moim.kakaoFor')
    if (kakaoFor === 'leave') {
      const back = (message) => { navigate(returnTo, { replace: true }); toast(message) }
      if (!code) return back('탈퇴하지 않았어요.')
      api.withdraw({ code, redirectUri: `${window.location.origin}/auth/kakao` })
        .then(clearSession)
        .then(() => { navigate('/', { replace: true }); toast('탈퇴했어요. 기록을 모두 지웠어요.') })
        .catch((e) => back(e.message))
      return
    }
    if (kakaoFor === 'message') {
      const turnOn = code
        ? api.kakaoMessageOn(code, `${window.location.origin}/auth/kakao`).then(() => '카카오톡 메시지를 켰어요.')
        : Promise.resolve('카카오톡 메시지를 켜지 않았어요.')
      turnOn.catch((e) => e.message).then((message) => {
        navigate(returnTo, { replace: true })
        toast(message)
      })
      return
    }
    if (!code) {
      navigate(returnTo, { replace: true })
      return
    }
    api.kakaoLogin(code, `${window.location.origin}/auth/kakao`)
      .then((res) => {
        signIn(res)
        navigate(returnTo, { replace: true })
      })
      .catch((e) => setError(e.message))
  }, [navigate, signIn, clearSession, toast])

  return <div className="empty-page">{error || '카카오에서 돌아오는 중…'}</div>
}
