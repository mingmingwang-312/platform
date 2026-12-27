import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api.js'
import GroupBadge from '../components/GroupBadge.jsx'
import { ChevronIcon, PlusIcon } from '../components/Icons.jsx'
import { useToast } from '../components/Toast.jsx'
import TopBar from '../components/TopBar.jsx'

/** 내가 방장인 게시판 방끼리의 연결 목록. */
export default function LinksPage() {
  const toast = useToast()
  const [rooms, setRooms] = useState(null)
  useEffect(() => { api.links().then(setRooms).catch((e) => toast(e.message)) }, [toast])

  const links = [...new Set((rooms ?? []).map((r) => r.linkId).filter(Boolean))].map((id) => [id, rooms.filter((r) => r.linkId === id)])
  const free = (rooms ?? []).filter((r) => !r.linkId)
  return (
    <div className="page">
      <TopBar title="내 방 연결" />
      {rooms && (
        <main className="col gap-20 pad-20-16">
          <div className="col gap-4">
            <h2 className="h1">내 방끼리 연결해 보세요</h2>
            <p className="text-14 muted lh">연결한 방끼리만 소모임을 서로 보여줄 수 있어요. 멤버 목록, 공지, 게시글은 보이지 않아요.</p>
          </div>
          {links.length > 0 && (
            <section className="col gap-10">
              <h3 className="h2">서로 연결된 방</h3>
              <div className="list-card">
                {links.map(([linkId, list]) => (
                  <Link key={linkId} to={`/links/${linkId}`} className="member-row">
                    <span className="badge-stack">{list.slice(0, 3).map((r) => <GroupBadge key={r.id} group={r} size={40} />)}</span>
                    <span className="grow min0 strong text-15 lh">{list.map((r) => r.name).join(', ')}</span>
                    <ChevronIcon width={18} height={18} />
                  </Link>
                ))}
              </div>
            </section>
          )}
          {free.length >= 2 && <Link to="/links/new" className="btn ghost dashed"><PlusIcon width={18} height={18} />새 연결 만들기</Link>}
          {rooms.length < 2 && <div className="empty-card">연결하려면 내가 방장인 게시판 방이 두 개 이상 있어야 해요.</div>}
          {free.length > 0 && (
            <section className="col gap-10">
              <h3 className="h2">연결하지 않은 방</h3>
              <div className="list-card">
                {free.map((r) => (
                  <div key={r.id} className="member-row">
                    <GroupBadge group={r} size={40} />
                    <span className="col grow min0"><span className="text-15 strong ellipsis">{r.name}</span><span className="text-13 muted">멤버 {r.memberCount}명</span></span>
                  </div>
                ))}
              </div>
            </section>
          )}
        </main>
      )}
    </div>
  )
}
