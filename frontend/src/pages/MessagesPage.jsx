import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api.js'
import { MailIcon } from '../components/Icons.jsx'
import { ProfileAvatar } from '../components/ProfilePeek.jsx'
import TopBar from '../components/TopBar.jsx'
import { timeAgo } from '../format.js'

export default function MessagesPage() {
  const [list, setList] = useState(null)
  useEffect(() => {
    api.messages().then((l) => { setList(l); api.readMessages().catch(() => {}) }).catch(() => setList([]))
  }, [])
  return (
    <div className="page bg-soft">
      <TopBar title="받은 메시지" />
      <main className="col gap-12 pad-20-16">
        {list?.length === 0 && <div className="empty-page"><MailIcon width={28} height={28} />받은 메시지가 없어요.</div>}
        {list?.map((m) => (
          <div key={m.id} className={`msg-card ${m.read ? '' : 'unread'}`}>
            <div className="row gap-10">
              <ProfileAvatar user={m.sender} groupId={m.groupId} size={36} />
              <div className="col grow">
                <span className="text-14 strong">{m.sender.name}</span>
                <span className="text-12 muted">{m.groupName} 운영진 · {timeAgo(m.createdAt)}</span>
              </div>
            </div>
            <p className="text-15 lh-16">{m.body}</p>
            {m.askProfile && <Link to={`/me?g=${m.groupId}`} className="btn primary">닉네임 바꾸기</Link>}
          </div>
        ))}
      </main>
    </div>
  )
}
