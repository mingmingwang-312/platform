import { useState } from 'react'
import { api } from '../api.js'
import { won } from '../format.js'
import { CloseIcon, PlusIcon } from './Icons.jsx'
import Sheet from './Sheet.jsx'
import { useToast } from './Toast.jsx'

export function CompanionAvatar({ name, size = 28 }) {
  return <span className="avatar companion-avatar" style={{ width: size, height: size, fontSize: Math.round(size * 0.4) }} aria-hidden="true">{[...name][0]}</span>
}

/**
 * 참석 카드 아래의 동반인 목록. 내가 데려오는 사람은 빼거나 더할 수 있다.
 * others([{ owner, name }])는 다른 멤버의 동반인으로, 서버가 관리하는 사람(방장·부방장, 게시글이면 글쓴이도)에게만 보내고 보기만 한다.
 */
export default function Companions({ post, setPost, others }) {
  const toast = useToast()
  const [open, setOpen] = useState(false)
  const [names, setNames] = useState([''])
  const [busy, setBusy] = useState(false)
  const { myCompanions, companionsAllowed, open: attendOpen, myStatus } = post.attendance
  const canChange = attendOpen && myStatus === 'GOING'
  const canAdd = canChange && companionsAllowed

  const save = async (next) => {
    setBusy(true)
    try {
      setPost(await api.setCompanions(post.id, next))
      return true
    } catch (e) {
      toast(e.message)
      return false
    } finally {
      setBusy(false)
    }
  }

  const added = names.map((n) => n.trim()).filter(Boolean)
  const submit = async (e) => {
    e.preventDefault()
    if (added.length && await save([...myCompanions, ...added])) setOpen(false)
  }

  if (!canAdd && myCompanions.length === 0 && others.length === 0) return null
  const people = 1 + myCompanions.length + added.length
  return (
    <div className="companions">
      {myCompanions.map((name, i) => (
        <div key={`${i}-${name}`} className="row gap-10">
          <CompanionAvatar name={name} size={32} />
          <span className="text-15 grow ellipsis">{name}</span>
          <span className="text-13 muted">동반</span>
          {canChange && (
            <button type="button" className="icon-btn muted" aria-label={`${name} 빼기`} disabled={busy}
              onClick={() => save(myCompanions.filter((_, j) => j !== i))}><CloseIcon width={18} height={18} /></button>
          )}
        </div>
      ))}
      {others.map(({ owner, name }, i) => (
        <div key={`${owner.id}-${i}`} className="row gap-10 companion-other">
          <CompanionAvatar name={name} size={32} />
          <span className="text-15 grow ellipsis">{name}</span>
          <span className="text-13 muted companion-of">{owner.name}님 동반</span>
        </div>
      ))}
      {canAdd && (
        <button type="button" className="btn dashed full" onClick={() => { setNames(['']); setOpen(true) }}>
          <PlusIcon width={18} height={18} />같이 오는 사람 추가
        </button>
      )}
      <Sheet open={open} onClose={() => setOpen(false)} title="같이 오는 사람">
        <form className="col gap-12 pad-sheet" onSubmit={submit}>
          {names.map((name, i) => (
            <div key={i} className="row gap-4">
              <input className="grow" value={name} maxLength={20} placeholder="이름" aria-label={`같이 오는 사람 ${i + 1} 이름`} autoFocus={i === names.length - 1}
                onChange={(e) => setNames(names.map((x, j) => (j === i ? e.target.value : x)))} />
              {names.length > 1 && (
                <button type="button" className="icon-btn muted" aria-label="이름 칸 지우기" onClick={() => setNames(names.filter((_, j) => j !== i))}><CloseIcon width={18} height={18} /></button>
              )}
            </div>
          ))}
          <button type="button" className="btn dashed" onClick={() => setNames([...names, ''])}><PlusIcon width={18} height={18} />한 명 더</button>
          <div className="companion-sum">
            <div className="row between"><span className="muted">참석 인원</span><span className="strong">나 포함 {people}명</span></div>
            {post.fee && <div className="row between"><span className="muted">회비</span><span className="strong">{won(post.fee.amount * people)}</span></div>}
          </div>
          <button className="btn primary big" disabled={busy || added.length === 0}>추가하기</button>
        </form>
      </Sheet>
    </div>
  )
}
