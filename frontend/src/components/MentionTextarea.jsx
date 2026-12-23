import { useMemo, useRef, useState } from 'react'
import Avatar from './Avatar.jsx'

/** 글을 태그인 부분과 아닌 부분으로 나눈다. 실제로 알림이 가는 이름(모임 멤버, 모두)만 태그로 본다. */
export function findTags(text, members, meId) {
  const names = [...members.filter((m) => m.user.id !== meId).map((m) => m.user.name), '모두'].sort((a, b) => b.length - a.length)
  const escaped = names.map((n) => n.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'))
  return text.split(new RegExp(`(@(?:${escaped.join('|')}))`, 'g')).map((part, i) => ({ text: part, tag: i % 2 === 1 }))
}

/** @를 치면 모임 멤버를 골라 태그할 수 있는 입력창. 태그된 이름은 글이 올라갔을 때처럼 색으로 보여 준다. */
export default function MentionTextarea({ value, onChange, members = [], meId, textareaRef, ...props }) {
  const innerRef = useRef()
  const ref = textareaRef ?? innerRef
  const mirrorRef = useRef()
  const [query, setQuery] = useState(null)

  const detect = (text, caret) => {
    const before = text.slice(0, caret)
    const m = before.match(/@([^\s@]*)$/)
    setQuery(m ? m[1] : null)
  }

  const candidates = useMemo(() => {
    if (query === null) return []
    const list = members.filter((m) => m.user.id !== meId && m.user.name.includes(query)).slice(0, 5)
    return [...list.map((m) => ({ id: m.user.id, name: m.user.name, user: m.user })), { id: 'all', name: '모두', label: '모두에게 알리기' }]
  }, [query, members, meId])

  const pick = (name) => {
    const el = ref.current
    const caret = el.selectionStart
    const before = value.slice(0, caret).replace(/@([^\s@]*)$/, `@${name} `)
    const next = before + value.slice(caret)
    onChange(next)
    setQuery(null)
    requestAnimationFrame(() => {
      el.focus()
      el.setSelectionRange(before.length, before.length)
    })
  }

  return (
    <div className="mention-box">
      <div className="mention-input">
      {/* 글자는 뒤에 겹친 층이 그리고, 입력창은 커서와 선택만 보여 준다. */}
      <div ref={mirrorRef} className={`mention-mirror ${props.className ?? ''}`} aria-hidden="true">
        {findTags(value, members, meId).map((t, i) => (t.tag ? <span key={i} className="mention">{t.text}</span> : t.text))}{'\n'}
      </div>
      <textarea
        ref={ref}
        value={value}
        onScroll={(e) => { mirrorRef.current.scrollTop = e.target.scrollTop }}
        onChange={(e) => { onChange(e.target.value); detect(e.target.value, e.target.selectionStart) }}
        onClick={(e) => detect(value, e.target.selectionStart)}
        onBlur={() => setTimeout(() => setQuery(null), 150)}
        {...props}
      />
      </div>
      {candidates.length > 0 && (
        <div className="mention-list" role="listbox" aria-label="태그할 멤버">
          {candidates.map((c, i) => (
            <button type="button" role="option" aria-selected={i === 0} key={c.id} className="mention-option"
              onMouseDown={(e) => e.preventDefault()} onClick={() => pick(c.name)}>
              {c.user ? <Avatar user={c.user} size={28} /> : <span className="avatar at" style={{ width: 28, height: 28 }}>@</span>}
              <span>{c.label ?? c.name}</span>
            </button>
          ))}
        </div>
      )}
    </div>
  )
}
