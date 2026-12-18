import { useMemo, useRef, useState } from 'react'
import Avatar from './Avatar.jsx'

/** @를 치면 모임 멤버를 골라 태그할 수 있는 입력창. */
export default function MentionTextarea({ value, onChange, members = [], meId, textareaRef, ...props }) {
  const innerRef = useRef()
  const ref = textareaRef ?? innerRef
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
      <textarea
        ref={ref}
        value={value}
        onChange={(e) => { onChange(e.target.value); detect(e.target.value, e.target.selectionStart) }}
        onClick={(e) => detect(value, e.target.selectionStart)}
        onBlur={() => setTimeout(() => setQuery(null), 150)}
        {...props}
      />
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
