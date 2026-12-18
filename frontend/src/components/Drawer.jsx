import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { shortDate } from '../format.js'
import Avatar from './Avatar.jsx'
import { BellIcon, CloseIcon, MailIcon, PlusIcon } from './Icons.jsx'

export default function Drawer({ open, onClose, currentId }) {
  const { user } = useAuth()
  const [data, setData] = useState(null)
  const [unread, setUnread] = useState(null)

  useEffect(() => {
    if (!open || !user) return
    api.myGroups().then(setData).catch(() => {})
    api.unread().then(setUnread).catch(() => {})
  }, [open, user])

  useEffect(() => {
    if (!open) return
    const onKey = (e) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [open, onClose])

  if (!open) return null
  const active = data?.active ?? []
  const ended = data?.ended ?? []
  return (
    <div className="drawer-layer">
      <div className="scrim" onClick={onClose} />
      <nav className="drawer" aria-label="내 모임">
        <div className="drawer-head">
          <Avatar user={user} size={44} />
          <div className="grow col">
            <Link to="/me" className="strong" onClick={onClose}>{user?.name}</Link>
            <span className="small muted">{user?.guest ? '게스트' : '카카오 프로필 연결됨'}</span>
          </div>
          <button className="icon-btn muted" aria-label="닫기" onClick={onClose}><CloseIcon width={20} height={20} /></button>
        </div>
        <div className="drawer-scroll">
          <div className="drawer-section">
            <span className="drawer-label">진행 중인 모임</span>
            {active.map((g) => (
              <Link key={g.id} to={g.myStatus === 'PENDING' ? '/' : `/g/${g.id}`} onClick={onClose}
                className={`drawer-item ${g.id === currentId ? 'current' : ''}`}>
                <span className="group-badge" style={{ background: g.id === currentId ? '#2F6B4F' : '#A9B8DA', color: g.id === currentId ? '#fff' : '#1B1A17' }}>
                  {g.name[0]}
                </span>
                <span className="grow col min0">
                  <span className={`ellipsis ${g.id === currentId ? 'strong' : 'medium'}`}>{g.name}</span>
                  <span className="small muted ellipsis">
                    {g.myStatus === 'PENDING' ? '입장 승인 대기 중'
                      : g.next?.eventAt ? `${shortDate(g.next.eventAt)}${g.next.attendanceEnabled ? ` · 참석 ${g.next.going}명` : ''}`
                      : `다음 일정 미정 · 멤버 ${g.memberCount}명`}
                  </span>
                </span>
                {g.mentioned ? <span className="mention-mark">@나</span>
                  : g.newPosts > 0 ? <span className="count-badge">{g.newPosts}</span> : null}
              </Link>
            ))}
            <Link to="/new" className="drawer-item add" onClick={onClose}>
              <span className="group-badge dashed"><PlusIcon width={18} height={18} /></span>
              새 모임 만들기
            </Link>
          </div>
          {ended.length > 0 && (
            <>
              <div className="divider" />
              <div className="drawer-section">
                <span className="drawer-label">지난 모임</span>
                {ended.slice(0, 3).map((g) => (
                  <Link key={g.id} to={`/g/${g.id}`} onClick={onClose} className="drawer-item past">
                    <span className="ellipsis">{g.name}</span>
                    <span className="small">{g.endedAt ? shortDate(g.endedAt).split(' ')[0] : ''}</span>
                  </Link>
                ))}
                <Link to="/past" className="drawer-item past link" onClick={onClose}>지난 모임 전체 보기 ({ended.length})</Link>
              </div>
            </>
          )}
        </div>
        <div className="drawer-foot">
          <Link to="/notifications" onClick={onClose} className="drawer-foot-item">
            <BellIcon width={20} height={20} />알림 · 나를 태그한 글
            {unread?.notifications > 0 && <span className="count-badge">{unread.notifications}</span>}
          </Link>
          <Link to="/messages" onClick={onClose} className="drawer-foot-item">
            <MailIcon width={20} height={20} />받은 메시지
            {unread?.messages > 0 && <span className="count-badge">{unread.messages}</span>}
          </Link>
        </div>
      </nav>
    </div>
  )
}
