import { useEffect, useState } from 'react'
import { useParams } from 'react-router'
import { api } from '../api.js'
import { CompanionAvatar } from '../components/Companions.jsx'
import { CheckIcon } from '../components/Icons.jsx'
import { ProfileAvatar } from '../components/ProfilePeek.jsx'
import { useToast } from '../components/Toast.jsx'
import TopBar from '../components/TopBar.jsx'
import { roleLabel, won } from '../format.js'

const people = (list) => list.reduce((sum, a) => sum + 1 + a.companions.length, 0)

function Row({ a, groupId, right }) {
  return (
    <div className="member-row attendee">
      <div className="row gap-10">
        <ProfileAvatar user={a.user} role={a.role} groupId={groupId} size={36} />
        <div className="col grow min0">
          <span className="text-15 ellipsis">{a.user.name}{a.role && a.role !== 'MEMBER' && <span className="role-tag">{roleLabel(a.role)}</span>}{a.room && <span className="pill green room-pill">{a.room}</span>}</span>
          {a.fee && <span className="text-13 muted">{won(a.fee.amount)}{a.fee.people > 1 ? ` · ${a.fee.people}명` : ''}</span>}
        </div>
        {right}
      </div>
      {a.companionCount > a.companions.length && <span className="text-13 muted companion-row">{a.user.name}님 동반 {a.companionCount}명</span>}
      {a.companions.map((name, i) => (
        <div key={i} className="row gap-8 companion-row">
          <CompanionAvatar name={name} />
          <span className="text-14 ellipsis">{name}</span>
          <span className="text-13 muted companion-of">{a.user.name}님 동반</span>
        </div>
      ))}
    </div>
  )
}

function Section({ title, list, children }) {
  if (list.length === 0) return null
  return (
    <section className="col gap-10">
      <h2 className="h2">{title} {people(list)}명</h2>
      <div className="list-card">{list.map(children)}</div>
    </section>
  )
}

export default function AttendancePage() {
  const { postId } = useParams()
  const toast = useToast()
  const [data, setData] = useState(null)
  const [groupId, setGroupId] = useState(null)
  const [busy, setBusy] = useState(false)
  useEffect(() => { api.post(postId).then((p) => setGroupId(p.groupId)).catch(() => {}) }, [postId])
  useEffect(() => { api.attendance(postId).then(setData).catch((e) => toast(e.message)) }, [postId, toast])

  const confirmFee = async (a, confirmed) => {
    setBusy(true)
    try {
      setData(await api.confirmFee(postId, a.user.id, confirmed))
      toast(confirmed ? `${a.user.name}님 입금을 확인했어요.` : `${a.user.name}님 입금 확인을 취소했어요.`)
    } catch (e) {
      toast(e.message)
    } finally {
      setBusy(false)
    }
  }

  const total = data?.feeTotal // 관리하는 사람에게만 온다
  const byStatus = (status) => data.going.filter((a) => a.fee?.status === status)
  const row = (right) => (a) => <Row key={a.user.id} a={a} groupId={groupId} right={right?.(a)} />
  const confirmButton = (primary) => (a) => (
    <button className={`btn mini fee-check ${primary ? 'primary' : ''}`} disabled={busy} aria-label={`${a.user.name} 입금 확인`} onClick={() => confirmFee(a, true)}>입금 확인</button>
  )
  const confirmedButton = (a) => a.fee && (
    <button className="btn mini fee-check done" disabled={busy} aria-label={`${a.user.name} 입금 확인 취소`} onClick={() => confirmFee(a, false)}><CheckIcon width={14} height={14} />확인됨</button>
  )
  return (
    <div className="page bg-soft">
      <TopBar title="참석 명단" />
      {data && (
        <main className="col gap-20 pad-20-16">
          {total && (
            <section className="group-card" aria-label="모인 회비">
              <div className="row between">
                <h2 className="h2">모인 회비</h2>
                <span className="text-14 muted">1인 {won(total.amount)}</span>
              </div>
              <div><span className="fee-amount">{won(total.collected)}</span> <span className="text-15 muted">/ {won(total.expected)}</span></div>
              <div className="fee-progress"><div style={{ width: `${total.expected ? Math.min(100, (total.collected / total.expected) * 100) : 0}%` }} /></div>
            </section>
          )}
          {total ? (
            <>
              <Section title="송금 완료" list={byStatus('SENT')}>{row(confirmButton(true))}</Section>
              <Section title="송금 전" list={byStatus('WAITING')}>{row(confirmButton(false))}</Section>
              <Section title="입금 확인됨" list={byStatus('CONFIRMED')}>{row(confirmedButton)}</Section>
              {data.going.length === 0 && <div className="empty-card">아직 참석한 사람이 없어요.</div>}
            </>
          ) : (
            <section className="col gap-10">
              <h2 className="h2">참석 {data.goingCount}{data.capacity ? ` / ${data.capacity}` : ''}명</h2>
              <div className="list-card">
                {data.going.length === 0 && <p className="pad-12 text-14 muted">아직 참석한 사람이 없어요.</p>}
                {data.going.map(row())}
              </div>
            </section>
          )}
          <Section title="못 가요" list={data.notGoing}>{row(confirmedButton)}</Section>
        </main>
      )}
    </div>
  )
}
