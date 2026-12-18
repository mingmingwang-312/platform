import { useState } from 'react'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { APP_NAME } from '../config.js'

export function KakaoButton({ children = '카카오로 시작하기', returnTo }) {
  const { startKakao } = useAuth()
  return (
    <button type="button" className="btn kakao" onClick={() => startKakao(returnTo)}>
      <svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true"><path fill="#191919" d="M12 4C7 4 3 7.1 3 11c0 2.5 1.7 4.7 4.2 6l-.9 3.4c-.1.3.3.5.5.3l4-2.7c.4 0 .8.1 1.2.1 5 0 9-3.1 9-7S17 4 12 4z" /></svg>
      {children}
    </button>
  )
}

export function NameForm({ submitLabel = '시작하기', onDone }) {
  const { signIn } = useAuth()
  const [name, setName] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const submit = async (e) => {
    e.preventDefault()
    if (!name.trim()) return setError('이름을 적어 주세요.')
    setBusy(true)
    try {
      const res = await api.guest(name)
      signIn(res)
      onDone?.(res.user)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }
  return (
    <form className="col gap-12" onSubmit={submit}>
      <label className="field">
        <span className="field-label">모임에서 쓸 이름</span>
        <input value={name} onChange={(e) => { setName(e.target.value); setError('') }} maxLength={20}
          placeholder="단톡방에서 쓰는 이름을 적어 주세요" autoComplete="nickname" />
      </label>
      {error && <p className="error">{error}</p>}
      <button className="btn primary" disabled={busy}>{submitLabel}</button>
    </form>
  )
}

export default function StartPage() {
  const { config } = useAuth()
  return (
    <div className="page start">
      <div className="start-hero">
        <span className="start-logo" aria-hidden="true">
          <svg width="34" height="34" viewBox="0 0 32 32"><circle cx="11" cy="12" r="3.5" fill="white" /><circle cx="21" cy="12" r="3.5" fill="white" /><path d="M5 25c1-4 3.5-6 6-6s5 2 6 6M15 25c1-4 3.5-6 6-6s5 2 6 6" stroke="white" strokeWidth="2" fill="none" /></svg>
        </span>
        <h1>{APP_NAME}</h1>
        <p className="muted">단톡방에서 나온 작은 모임,<br />참석 체크와 공지를 한곳에서.</p>
      </div>
      <div className="col gap-12 start-form">
        {config.kakaoLogin && (
          <>
            <KakaoButton />
            <div className="or"><span />또는 로그인 없이<span /></div>
          </>
        )}
        <NameForm />
      </div>
    </div>
  )
}
