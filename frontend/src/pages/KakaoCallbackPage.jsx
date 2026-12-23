import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { useToast } from '../components/Toast.jsx'

export default function KakaoCallbackPage() {
  const { signIn } = useAuth()
  const toast = useToast()
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const done = useRef(false)

  useEffect(() => {
    if (done.current) return
    done.current = true
    const code = new URLSearchParams(window.location.search).get('code')
    const returnTo = sessionStorage.getItem('moim.returnTo') || '/'
    const forMessage = sessionStorage.getItem('moim.kakaoFor') === 'message'
    sessionStorage.removeItem('moim.kakaoFor')
    if (forMessage) {
      const turnOn = code
        ? api.kakaoMessageOn(code, `${window.location.origin}/auth/kakao`).then(() => '카카오톡 메시지 알림을 켰어요.')
        : Promise.resolve('카카오톡 메시지 알림을 켜지 않았어요.')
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
  }, [navigate, signIn, toast])

  return <div className="empty-page">{error || '카카오에서 돌아오는 중…'}</div>
}
