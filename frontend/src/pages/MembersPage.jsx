import { useCallback, useEffect, useState } from 'react'
import { useParams } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { MoreIcon } from '../components/Icons.jsx'
import { ProfileAvatar } from '../components/ProfilePeek.jsx'
import Sheet, { SheetAction } from '../components/Sheet.jsx'
import { useToast } from '../components/Toast.jsx'
import TopBar from '../components/TopBar.jsx'
import { roleLabel, timeAgo } from '../format.js'

const TEMPLATES = {
  who: '안녕하세요! 모임 운영진이에요. 누구신지 확인하려고 해요. 단톡방에서 쓰는 이름으로 닉네임을 바꿔 주실 수 있을까요?',
  rename: '안녕하세요! 모임에서 서로 알아볼 수 있게 닉네임을 단톡방 이름으로 바꿔 주세요.',
}

export default function MembersPage() {
  const { id } = useParams()
  const gid = Number(id)
  const { user } = useAuth()
  const toast = useToast()
  const [group, setGroup] = useState(null)
  const [data, setData] = useState(null)
  const [manage, setManage] = useState(null)
  const [dm, setDm] = useState(null)
  const [dmText, setDmText] = useState(TEMPLATES.who)
  const [askProfile, setAskProfile] = useState(true)

  const load = useCallback(() => {
    api.group(gid).then(setGroup).catch(() => {})
    api.members(gid).then(setData).catch((e) => toast(e.message))
  }, [gid, toast])
  useEffect(load, [load])

  const run = async (fn, msg) => {
    setManage(null)
    try {
      await fn()
      if (msg) toast(msg)
      load()
    } catch (e) {
      toast(e.message)
    }
  }

  const openDm = (m) => {
    setManage(null)
    setDm(m)
    setDmText(TEMPLATES.who)
    setAskProfile(true)
  }

  const send = async () => {
    try {
      await api.sendMessage(gid, dm.user.id, dmText, askProfile)
      toast(`${dm.user.name}님에게 메시지를 보냈어요.`)
      setDm(null)
    } catch (e) {
      toast(e.message)
    }
  }

  const myRole = group?.myRole
  const manager = myRole === 'OWNER' || myRole === 'MANAGER'
  const owner = myRole === 'OWNER'
  const canKick = (m) => m.role === 'MEMBER' ? manager : m.role === 'MANAGER' && owner
  const unknownGuest = (u) => u.guest && (u.name.length < 2 || /^[ㄱ-ㅎㅏ-ㅣ0-9?.!~^_\-\s]+$/.test(u.name))

  return (
    <div className="page bg-soft">
      <TopBar title={data ? `멤버 ${data.members.length}명` : '멤버'} to={`/g/${gid}`} />
      {data && (
        <main className="col gap-20 pad-20-16">
          {data.pending.length > 0 && (
            <section className="col gap-10">
              <h2 className="h2">입장 승인 대기 {data.pending.length}</h2>
              <div className="list-card">
                {data.pending.map((m) => (
                  <div key={m.user.id} className="member-row">
                    <ProfileAvatar user={m.user} role={m.role} groupId={gid} size={40} />
                    <div className="col grow min0">
                      <span className="text-15 medium ellipsis">{m.user.name}</span>
                      <span className="text-12 muted">{m.user.guest ? '게스트' : '카카오'} · {timeAgo(m.joinedAt)} 요청</span>
                    </div>
                    <button className="btn mini ghost" onClick={() => run(() => api.reject(gid, m.user.id))}>거절</button>
                    <button className="btn mini primary" onClick={() => run(() => api.approve(gid, m.user.id), `${m.user.name}님을 승인했어요.`)}>승인</button>
                  </div>
                ))}
              </div>
            </section>
          )}
          <section className="col gap-10">
            <h2 className="h2">멤버</h2>
            <div className="list-card">
              {data.members.map((m) => {
                const me = m.user.id === user.id
                const unknown = unknownGuest(m.user)
                return (
                  <div key={m.user.id} className="member-row">
                    <ProfileAvatar user={m.user} role={m.role} groupId={gid} size={40} />
                    <div className="col grow min0">
                      <span className="text-15 medium ellipsis">{m.user.name}{me && ' (나)'}{m.room && <span className="pill green room-pill">{m.room}</span>}</span>
                      {unknown && <span className="text-12 warn-ink">게스트 · 누구인지 확인 필요</span>}
                      {!unknown && m.user.guest && <span className="text-12 muted">게스트</span>}
                    </div>
                    {m.role !== 'MEMBER' && <span className="pill green">{roleLabel(m.role)}</span>}
                    {manager && !me && unknown && <button className="btn mini ghost" onClick={() => openDm(m)}>메시지</button>}
                    {manager && !me && (
                      <button className="icon-btn muted" aria-label={`${m.user.name} 관리`} onClick={() => setManage(m)}><MoreIcon width={20} height={20} /></button>
                    )}
                  </div>
                )
              })}
            </div>
          </section>
        </main>
      )}

      <Sheet open={!!manage} onClose={() => setManage(null)} title={manage?.user.name}>
        {manage && (
          <>
            <SheetAction onClick={() => openDm(manage)}>메시지 보내기</SheetAction>
            {owner && manage.role === 'MEMBER' && <SheetAction onClick={() => run(() => api.setRole(gid, manage.user.id, 'MANAGER'), '부방장으로 정했어요.')}>부방장 지정</SheetAction>}
            {owner && manage.role === 'MANAGER' && <SheetAction onClick={() => run(() => api.setRole(gid, manage.user.id, 'MEMBER'), '부방장을 해제했어요.')}>부방장 해제</SheetAction>}
            {owner && (
              <SheetAction onClick={() => confirm(`${manage.user.name}님에게 방장을 넘길까요? 나는 부방장이 돼요.`) && run(() => api.setRole(gid, manage.user.id, 'OWNER'), '방장을 넘겼어요.')}>
                방장 넘기기
              </SheetAction>
            )}
            {canKick(manage) && (
              <SheetAction danger onClick={() => confirm(`${manage.user.name}님을 내보낼까요?`) && run(() => api.kick(gid, manage.user.id), '내보냈어요.')}>
                내보내기
              </SheetAction>
            )}
          </>
        )}
      </Sheet>

      <Sheet open={!!dm} onClose={() => setDm(null)} title={dm ? `'${dm.user.name}'님에게 메시지` : ''}>
        <div className="col gap-12 pad-sheet">
          <div className="row gap-8 wrap">
            <button type="button" className={`chip ${dmText === TEMPLATES.who ? 'on' : ''}`} onClick={() => setDmText(TEMPLATES.who)}>누구신지 알려주세요</button>
            <button type="button" className={`chip ${dmText === TEMPLATES.rename ? 'on' : ''}`} onClick={() => setDmText(TEMPLATES.rename)}>닉네임 변경 요청</button>
          </div>
          <label className="field">메시지
            <textarea rows={3} value={dmText} onChange={(e) => setDmText(e.target.value)} maxLength={1000} />
          </label>
          <label className="check"><input type="checkbox" checked={askProfile} onChange={(e) => setAskProfile(e.target.checked)} />프로필 변경 버튼 같이 보내기</label>
          <button className="btn primary" onClick={send} disabled={!dmText.trim()}>보내기</button>
        </div>
      </Sheet>
    </div>
  )
}
