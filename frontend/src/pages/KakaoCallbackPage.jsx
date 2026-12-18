import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'

export default function KakaoCallbackPage() {
  const { signIn } = useAuth()
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const done = useRef(false)

  useEffect(() => {
    if (done.current) return
    done.current = true
    const code = new URLSearchParams(window.location.search).get('code')
    const returnTo = sessionStorage.getItem('moim.returnTo') || '/'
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
  }, [navigate, signIn])

  return <div className="empty-page">{error || '카카오 로그인 중…'}</div>
}
