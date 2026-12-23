import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api.js'
import Avatar from '../components/Avatar.jsx'
import { BellIcon, MailIcon } from '../components/Icons.jsx'
import { KakaoMessageSetting } from '../components/KakaoMessageSetting.jsx'
import { PushSetting } from '../components/PushPrompt.jsx'
import TopBar from '../components/TopBar.jsx'
import { timeAgo } from '../format.js'

const target = (n) => {
  if (n.type === 'JOIN_REQUEST') return `/g/${n.groupId}/members`
  if (n.postId && n.type === 'NOTICE') return `/g/${n.groupId}/notice/${n.postId}`
  if (n.postId) return `/p/${n.postId}`
  if (n.type === 'REJECTED') return '/'
  return `/g/${n.groupId}`
}

export default function NotificationsPage() {
  const [list, setList] = useState(null)
  const [unread, setUnread] = useState(null)
  useEffect(() => {
    api.notifications().then((l) => { setList(l); api.readNotifications().catch(() => {}) }).catch(() => setList([]))
    api.unread().then(setUnread).catch(() => {})
  }, [])
  return (
    <div className="page">
      <TopBar title="알림" to="/" />
      <PushSetting />
      <KakaoMessageSetting />
      <Link to="/messages" className="row gap-10 msg-link">
        <MailIcon width={20} height={20} /><span className="grow text-15">받은 메시지</span>
        {unread?.messages > 0 && <span className="count-badge">{unread.messages}</span>}
      </Link>
      <main>
        {list?.length === 0 && <div className="empty-page"><BellIcon width={28} height={28} />새 알림이 없어요.</div>}
        {list?.map((n) => (
          <Link key={n.id} to={target(n)} className={`noti-row ${n.read ? '' : 'unread'}`}>
            {n.actor ? <Avatar user={n.actor} size={40} /> : <span className="avatar noti-icon" style={{ width: 40, height: 40 }}><BellIcon width={18} height={18} /></span>}
            <div className="col grow gap-2 min0">
              <span className="text-14 lh">{n.text}</span>
              <span className="text-12 muted">{n.groupName} · {timeAgo(n.createdAt)}</span>
            </div>
          </Link>
        ))}
      </main>
    </div>
  )
}
