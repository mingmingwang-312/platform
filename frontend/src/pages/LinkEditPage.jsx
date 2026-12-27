import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { api } from '../api.js'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import GroupBadge from '../components/GroupBadge.jsx'
import { useToast } from '../components/Toast.jsx'
import TopBar from '../components/TopBar.jsx'

/** 새 연결 만들기, 연결에 들어갈 방 바꾸기, 연결 풀기. */
export default function LinkEditPage() {
  const { linkId: param } = useParams()
  const linkId = param === 'new' ? null : param
  const navigate = useNavigate()
  const toast = useToast()
  const [rooms, setRooms] = useState(null)
  const [picked, setPicked] = useState([])
  const [busy, setBusy] = useState(false)
  const [asking, setAsking] = useState(false)

  useEffect(() => {
    api.links().then((list) => {
      setRooms(list)
      setPicked(list.filter((r) => linkId && r.linkId === linkId).map((r) => r.id))
    }).catch((e) => toast(e.message))
  }, [linkId, toast])

  const taken = (r) => r.linkId && r.linkId !== linkId
  const toggle = (id) => setPicked((p) => (p.includes(id) ? p.filter((x) => x !== id) : [...p, id]))
  const run = async (fn, msg) => {
    setBusy(true)
    try {
      await fn()
      toast(msg)
      navigate('/links', { replace: true })
    } catch (e) {
      toast(e.message)
      setBusy(false)
    }
  }
  const partners = (r) => rooms.filter((x) => x.linkId === r.linkId && x.id !== r.id).map((x) => x.name).join(', ')
  const list = rooms && [...rooms.filter((r) => !taken(r)), ...rooms.filter(taken)]

  return (
    <div className="page">
      <TopBar title={linkId ? '연결 바꾸기' : '새 연결 만들기'} close to="/links" />
      {rooms && (
        <main className="col gap-20 pad-20-16">
          <div className="col gap-4">
            <h2 className="h1">서로 연결할 방을 골라 주세요</h2>
            <p className="text-14 muted lh">내가 방장인 게시판 방만 나와요. 한 방은 한 연결에만 넣을 수 있어요.</p>
          </div>
          <div className="list-card">
            {list.map((r) => (
              <label key={r.id} className="member-row link-pick">
                <GroupBadge group={r} size={40} />
                <span className="col grow min0">
                  <span className={`text-15 strong ellipsis ${taken(r) ? 'muted' : ''}`}>{r.name}</span>
                  <span className="text-13 muted">{taken(r) ? `${partners(r)}과(와) 연결돼 있어요` : `멤버 ${r.memberCount}명`}</span>
                </span>
                <input type="checkbox" checked={picked.includes(r.id)} disabled={!!taken(r)} onChange={() => toggle(r.id)} />
              </label>
            ))}
          </div>
          <p className="text-14 strong green" aria-live="polite">
            {picked.length < 2 ? '두 방 이상 골라야 연결돼요.' : `서로 연결: ${rooms.filter((r) => picked.includes(r.id)).map((r) => r.name).join(', ')}`}
          </p>
          <button className="btn primary big" disabled={busy || picked.length < 2} onClick={() => run(() => api.saveLink(linkId, picked), '방을 연결했어요.')}>{linkId ? '저장' : '연결하기'}</button>
          {linkId && <button className="btn ghost" disabled={busy} onClick={() => setAsking(true)}>연결 풀기</button>}
        </main>
      )}
      {asking && (
        <ConfirmDialog title="연결을 풀까요?" okLabel="연결 풀기" onOk={() => { setAsking(false); run(() => api.deleteLink(linkId), '연결을 풀었어요.') }} onCancel={() => setAsking(false)}>
          다른 방 게시판에서는 소모임이 사라져요. 이미 참여한 사람은 그대로 남아요.
        </ConfirmDialog>
      )}
    </div>
  )
}
