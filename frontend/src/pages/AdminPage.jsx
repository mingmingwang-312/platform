import { useCallback, useEffect, useState } from 'react'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import GroupBadge from '../components/GroupBadge.jsx'
import { TrashIcon } from '../components/Icons.jsx'
import { useToast } from '../components/Toast.jsx'
import TopBar from '../components/TopBar.jsx'
import { dateKey } from '../format.js'

const kindText = (g) => (g.boardName ? `${g.boardName}의 소모임` : g.board ? '게시판 방' : '모임')

/** 서비스 관리자가 모든 방을 보고 지우는 화면. 관리자가 아니면 관리자 등록에 쓸 계정 번호만 보여 준다. */
export default function AdminPage() {
  const { user } = useAuth()
  const toast = useToast()
  const [list, setList] = useState(null)
  const [denied, setDenied] = useState(false)
  const [error, setError] = useState('')
  const [query, setQuery] = useState('')
  const [target, setTarget] = useState(null)
  const [busy, setBusy] = useState(false)

  const load = useCallback(() => {
    setError('')
    api.adminGroups().then(setList).catch((e) => (e.status === 403 ? setDenied(true) : setError(e.message)))
  }, [])
  useEffect(load, [load])

  const remove = async () => {
    if (busy) return
    setBusy(true)
    try {
      await api.adminDeleteGroup(target.id)
      setList((l) => l.filter((g) => g.id !== target.id).map((g) => (target.board && g.boardId === target.id ? { ...g, boardName: null } : g)))
      toast('방을 지웠어요.')
    } catch (e) {
      toast(e.message)
      if (e.status === 404) load() // 그사이 이미 지워진 방
    } finally {
      setBusy(false)
      setTarget(null)
    }
  }

  const word = query.trim().toLowerCase()
  const shown = (list ?? []).filter((g) => [g.name, g.intro, g.ownerName].some((s) => s?.toLowerCase().includes(word)))
  return (
    <div className="page bg-soft">
      <TopBar title="방 관리" />
      <main className="col gap-16 pad-20-16">
        {denied && (
          <div className="empty-card">관리자 계정이 아니에요.<br />내 계정 번호: <strong className="tabular">{user.id}</strong></div>
        )}
        {error && <div className="empty-card">{error}<br /><button className="btn mini" onClick={load}>다시 불러오기</button></div>}
        {list && (
          <>
            <label className="field">
              <span className="field-label">전체 방 {list.length}개</span>
              <input type="search" value={query} onChange={(e) => setQuery(e.target.value)} placeholder="방 이름, 소개, 방장 이름으로 찾기" />
            </label>
            {shown.length === 0 && <div className="empty-card">{word ? '찾는 방이 없어요.' : '방이 없어요.'}</div>}
            {shown.length > 0 && (
              <div className="list-card">
                {shown.map((g) => (
                  <div key={g.id} className="member-row admin-room">
                    <GroupBadge group={g} size={40} />
                    <span className="col gap-2 grow min0">
                      <span className="text-15 strong">{g.name}</span>
                      {g.intro && <span className="text-13">{g.intro}</span>}
                      <span className="text-13 muted">{kindText(g)}{g.ended ? ' · 종료' : ''} · 방장 {g.ownerName}</span>
                      <span className="text-13 muted">멤버 {g.memberCount}명 · 글 {g.postCount}개 · {dateKey(new Date(g.createdAt))}</span>
                    </span>
                    <button className="icon-btn muted" aria-label={`${g.name} 지우기`} onClick={() => setTarget(g)}><TrashIcon width={20} height={20} /></button>
                  </div>
                ))}
              </div>
            )}
          </>
        )}
      </main>
      {target && (
        <ConfirmDialog title="이 방을 지울까요?" okLabel={busy ? '지우는 중' : '지우기'} onOk={remove} onCancel={() => !busy && setTarget(null)}>
          '{target.name}' 방의 글, 사진, 댓글이 모두 지워지고 되돌릴 수 없어요.
          {target.board && ' 이 방에서 연 소모임은 따로 남아요.'}
        </ConfirmDialog>
      )}
    </div>
  )
}
