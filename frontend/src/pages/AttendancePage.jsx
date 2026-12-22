import { useEffect, useState } from 'react'
import { useParams } from 'react-router'
import { api } from '../api.js'
import { ProfileAvatar } from '../components/ProfilePeek.jsx'
import TopBar from '../components/TopBar.jsx'
import { roleLabel } from '../format.js'

function Row({ a, groupId }) {
  return (
    <div className="member-row">
      <ProfileAvatar user={a.user} role={a.role} groupId={groupId} size={36} />
      <span className="grow text-15">{a.user.name}</span>
      {a.role && a.role !== 'MEMBER' && <span className="pill green">{roleLabel(a.role)}</span>}
    </div>
  )
}

export default function AttendancePage() {
  const { postId } = useParams()
  const [data, setData] = useState(null)
  const [groupId, setGroupId] = useState(null)
  useEffect(() => { api.post(postId).then((p) => setGroupId(p.groupId)).catch(() => {}) }, [postId])
  useEffect(() => { api.attendance(postId).then(setData).catch(() => {}) }, [postId])
  return (
    <div className="page bg-soft">
      <TopBar title="참석 명단" />
      {data && (
        <main className="col gap-20 pad-20-16">
          <section className="col gap-10">
            <h2 className="h2">참석 {data.going.length}{data.capacity ? ` / ${data.capacity}` : ''}명</h2>
            <div className="list-card">
              {data.going.length === 0 && <p className="pad-12 text-14 muted">아직 참석한 사람이 없어요.</p>}
              {data.going.map((a) => <Row key={a.user.id} a={a} groupId={groupId} />)}
            </div>
          </section>
          {data.notGoing.length > 0 && (
            <section className="col gap-10">
              <h2 className="h2">못 가요 {data.notGoing.length}명</h2>
              <div className="list-card">{data.notGoing.map((a) => <Row key={a.user.id} a={a} groupId={groupId} />)}</div>
            </section>
          )}
        </main>
      )}
    </div>
  )
}
