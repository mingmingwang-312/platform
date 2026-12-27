import { useEffect, useState } from 'react'
import { Link, Navigate, useNavigate, useParams } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import Avatar from '../components/Avatar.jsx'
import { BackIcon, CalendarIcon, LinkIcon, PinIcon } from '../components/Icons.jsx'
import { eventText } from '../format.js'

/** 참여하기 전에 보는 소모임. 글·명단·계좌는 참여해야 보인다. */
export default function MeetupPage() {
  const { meetupId } = useParams()
  const navigate = useNavigate()
  const { user } = useAuth()
  const [m, setM] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => { api.meetup(meetupId).then(setM).catch((e) => setError(e.message)) }, [meetupId])

  const back = () => (window.history.length > 1 ? navigate(-1) : navigate('/'))
  const join = async () => {
    setBusy(true)
    try {
      const r = await api.joinMeetup(meetupId)
      if (r.status === 'ACTIVE') navigate(`/g/${r.groupId}`, { replace: true })
      else setM({ ...m, myStatus: r.status })
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  if (error) return <div className="page"><div className="empty-page">{error}<Link to="/" className="btn ghost">내 모임으로</Link></div></div>
  if (!m) return <div className="page"><div className="loading" /></div>
  if (m.myStatus === 'ACTIVE') return <Navigate to={`/g/${m.id}`} replace />

  const left = m.capacity ? Math.max(0, m.capacity - m.going) : null
  return (
    <div className="page join">
      <div className="join-hero meetup-hero">
        <button className="icon-btn" aria-label="뒤로" onClick={back}><BackIcon /></button>
        {m.fromRoom
          ? <span className="room-from"><LinkIcon width={16} height={16} />{m.fromRoom}에서 연 소모임</span>
          : <span className="text-13 join-inviter">{m.boardName}의 소모임</span>}
        <h1>{m.name}</h1>
        {m.intro && <span className="text-14 join-intro">{m.intro}</span>}
        <span className="text-14 join-inviter"><Avatar user={m.host} size={22} />{m.host.name}님이 열었어요</span>
      </div>
      <main className="col gap-16 pad-20-16">
        <div className="info-card">
          <div className="row gap-8 text-15"><CalendarIcon width={18} height={18} />{m.eventAt ? eventText(m.eventAt) : '날짜 미정'}</div>
          {m.placeName && <div className="row gap-8 text-15"><PinIcon width={18} height={18} />{m.placeName}</div>}
          <div className="text-14 muted">{m.going}명 {m.eventAt ? '참석 중' : '참여 중'}{left != null ? ` · 남은 자리 ${left}` : ''}</div>
        </div>
        {m.ended ? <div className="empty-card">끝난 소모임이에요.</div> : m.myStatus === 'PENDING' ? (
          <div className="col gap-8 center pending-box">
            <span className="strong text-17">방장 승인을 기다리고 있어요</span>
            <span className="text-14 muted lh">승인되면 앱 안 알림으로 알려드려요.</span>
          </div>
        ) : (
          <>
            <div className="hint-box text-13">
              소모임 글, 참석 명단, 회비 계좌는 참여하면 볼 수 있어요.
              {m.fromRoom && ` 이 소모임에만 들어가고, ${m.fromRoom} 멤버가 되지는 않아요.`}
              {left === 0 && ' 이번 일정은 정원이 다 차서, 들어와도 참석으로 체크되지 않아요.'}
            </div>
            <div className="col gap-8">
              <div className="row gap-8 center-row text-14 muted"><Avatar user={user} size={24} />{user.name}(으)로 참여</div>
              <button className="btn primary big" onClick={join} disabled={busy}>{m.approvalRequired ? '참여 요청하기' : '참여하기'}</button>
            </div>
          </>
        )}
      </main>
    </div>
  )
}
