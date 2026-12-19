import { useEffect, useRef, useState } from 'react'
import { Link, Navigate, useNavigate, useParams } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import Avatar from '../components/Avatar.jsx'
import { APP_NAME } from '../config.js'

/** 복구 링크(/r/코드)로 들어왔을 때. 로그인 전이면 바로 그 계정으로 들어가고, 다른 계정으로 들어와 있으면 바꿀지 묻는다. */
export default function RecoverPage() {
  const { code } = useParams()
  const navigate = useNavigate()
  const { user, signIn } = useAuth()
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [done, setDone] = useState(false)
  const started = useRef(false)

  const recover = async () => {
    setBusy(true)
    try {
      const res = await api.recover(code)
      localStorage.setItem('moim.recoverySaved', String(res.user.id))
      signIn(res)
      setDone(true)
      navigate('/', { replace: true })
    } catch (e) {
      setError(e.message)
      setBusy(false)
    }
  }

  useEffect(() => {
    if (!user && !started.current) {
      started.current = true
      recover()
    }
  }, []) // eslint-disable-line react-hooks/exhaustive-deps

  if (error) {
    return (
      <div className="page"><div className="empty-page">{error}<Link to="/" className="btn ghost">{APP_NAME} 홈으로</Link></div></div>
    )
  }
  if (!user || done || busy) return <div className="page"><div className="loading" /></div>

  return (
    <div className="page">
      <main className="col gap-16 pad-20-16 recover-switch">
        <div className="col gap-8 center">
          <span className="strong text-17">다른 계정으로 바꿀까요?</span>
          <span className="row gap-8 center-row text-14 muted"><Avatar user={user} size={24} />지금은 {user.name}(으)로 들어와 있어요.</span>
          {user.guest && (
            <span className="text-13 muted lh">바꾸기 전에 지금 계정의 복구 코드를 챙겨 두지 않으면 지금 계정으로는 다시 들어올 수 없어요.</span>
          )}
        </div>
        <button className="btn primary big" onClick={recover} disabled={busy}>복구 링크의 계정으로 바꾸기</button>
        {user.guest && <Link to="/me" className="btn ghost">지금 계정 복구 코드 먼저 보기</Link>}
        <button className="btn ghost" onClick={() => navigate('/', { replace: true })}>그대로 두기</button>
      </main>
    </div>
  )
}
