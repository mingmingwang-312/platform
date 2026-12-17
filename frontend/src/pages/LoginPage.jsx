import { useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'
import { useAuth } from '../auth.jsx'

export default function LoginPage({ mode }) {
  const { user, login, signup } = useAuth()
  const navigate = useNavigate()
  const isSignup = mode === 'signup'
  const [form, setForm] = useState({ username: '', password: '', displayName: '' })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  if (user) return <Navigate to="/" replace />

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value })

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError('')
    try {
      if (isSignup) await signup(form.username, form.password, form.displayName)
      else await login(form.username, form.password)
      navigate('/')
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="auth-wrap">
      <form className="card auth-card" onSubmit={submit}>
        <h1 className="logo logo-lg">Snapfeed</h1>
        <p className="muted center">{isSignup ? '친구들의 사진과 이야기를 보려면 가입하세요.' : '다시 오신 걸 환영해요.'}</p>
        <label>
          <span>아이디</span>
          <input value={form.username} onChange={set('username')} autoComplete="username" autoCapitalize="none" placeholder="영문 소문자, 숫자, _ ." required />
        </label>
        {isSignup && (
          <label>
            <span>이름</span>
            <input value={form.displayName} onChange={set('displayName')} autoComplete="nickname" placeholder="프로필에 보일 이름" maxLength={50} />
          </label>
        )}
        <label>
          <span>비밀번호</span>
          <input type="password" value={form.password} onChange={set('password')} autoComplete={isSignup ? 'new-password' : 'current-password'} placeholder={isSignup ? '8자 이상' : ''} required />
        </label>
        {error && <p className="form-error" role="alert">{error}</p>}
        <button className="btn btn-primary btn-block" disabled={busy}>
          {busy ? '잠시만요…' : isSignup ? '가입하기' : '로그인'}
        </button>
        <p className="center muted switch">
          {isSignup ? <>이미 계정이 있나요? <Link to="/login">로그인</Link></> : <>계정이 없나요? <Link to="/signup">가입하기</Link></>}
        </p>
      </form>
    </div>
  )
}
