import { useEffect, useState } from 'react'
import { Link, Navigate, useNavigate, useParams } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import Avatar from '../components/Avatar.jsx'
import { CalendarIcon, PinIcon } from '../components/Icons.jsx'
import { APP_NAME } from '../config.js'
import { eventText } from '../format.js'
import { RecoverForm } from '../components/Recovery.jsx'
import { KakaoButton, NameForm, PolicyLink } from './StartPage.jsx'

export default function JoinPage() {
  const { code } = useParams()
  const navigate = useNavigate()
  const { user, config } = useAuth()
  const [g, setG] = useState(null)
  const [error, setError] = useState('')
  const [result, setResult] = useState(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    api.invite(code).then(setG).catch((e) => setError(e.message))
  }, [code, user])

  const join = async () => {
    setBusy(true)
    try {
      const r = await api.join(code)
      if (r.status === 'ACTIVE') navigate(`/g/${r.groupId}`, { replace: true })
      else setResult(r)
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  // 이름을 정하자마자 바로 참여
  const afterName = async () => {
    const r = await api.join(code).catch((e) => { setError(e.message); return null })
    if (!r) return
    if (r.status === 'ACTIVE') navigate(`/g/${r.groupId}`, { replace: true })
    else setResult(r)
  }

  if (error) {
    return (
      <div className="page"><div className="empty-page">{error}<Link to="/" className="btn ghost">{APP_NAME} 홈으로</Link></div></div>
    )
  }
  if (!g) return <div className="page"><div className="loading" /></div>

  if (g.myStatus === 'ACTIVE') return <Navigate to={`/g/${g.id}`} replace />
  const pending = result?.status === 'PENDING' || g.myStatus === 'PENDING'
  const next = g.next
  const left = g.capacity && next?.attendanceEnabled ? Math.max(0, g.capacity - next.going) : null

  return (
    <div className="page join">
      <div className="join-hero">
        <span className="text-13 join-inviter"><Avatar user={g.owner} size={22} />{g.owner.name}님이 모임에 초대했어요</span>
        <h1>{g.name}</h1>
        {g.intro && <span className="text-14 join-intro">{g.intro}</span>}
      </div>
      <main className="col gap-16 pad-20-16">
        {g.ended ? (
          <div className="empty-card">끝난 모임이에요.</div>
        ) : (
          <>
            <div className="info-card">
              {!(g.board && !next) && <div className="row gap-8 text-15"><CalendarIcon width={18} height={18} />{next?.eventAt ? `다음 일정 · ${eventText(next.eventAt)}` : '다음 일정 · 미정'}</div>}
              {next?.placeName && <div className="row gap-8 text-15"><PinIcon width={18} height={18} />{next.placeName}</div>}
              <div className="text-14 muted">
                {next?.attendanceEnabled && !g.board ? `${next.going}명 참석 중${left != null ? ` · 남은 자리 ${left}` : ''}` : `멤버 ${g.memberCount}명`}
              </div>
            </div>

            {pending ? (
              <div className="col gap-8 center pending-box">
                <span className="strong text-17">방장 승인을 기다리고 있어요</span>
                <span className="text-14 muted lh">승인되면 앱 안 알림으로 알려드려요.</span>
                <Link to="/" className="btn ghost">내 모임으로</Link>
              </div>
            ) : (
              <>
                {g.board && <div className="hint-box text-13">들어오면 이 방의 공지와 글, 소모임을 볼 수 있어요. 소모임은 마음에 드는 것만 골라 참여하면 돼요.</div>}
                {next?.attendanceEnabled && !g.board && (
                  <div className="hint-box text-13">
                    {left === 0 ? '이번 일정은 정원이 다 찼어요. 들어와서 다음 일정을 기다려 주세요.'
                      : '들어오면 다음 일정에 참석으로 체크돼요. 못 가게 되면 일정 공지에서 \'못 가요\'를 누르세요.'}
                  </div>
                )}
                {g.approvalRequired && <div className="text-13 muted center">방장 승인 후 들어올 수 있는 모임이에요.</div>}
                {user ? (
                  <div className="col gap-8">
                    <div className="row gap-8 center-row text-14 muted"><Avatar user={user} size={24} />{user.name}(으)로 참여</div>
                    <button className="btn primary big" onClick={join} disabled={busy}>{g.approvalRequired ? '참여 요청하기' : '참여하기'}</button>
                  </div>
                ) : (
                  <>
                    {config.kakaoLogin && (
                      <>
                        <KakaoButton returnTo={`/join/${code}`}>카카오로 참여하기</KakaoButton>
                        <div className="or"><span />또는 로그인 없이<span /></div>
                      </>
                    )}
                    <NameForm submitLabel={g.approvalRequired ? '이름으로 참여 요청하기' : '이름으로 참여하기'} onDone={afterName} />
                    <RecoverForm />
                    <PolicyLink />
                  </>
                )}
              </>
            )}
          </>
        )}
      </main>
    </div>
  )
}
