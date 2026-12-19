import { useState } from 'react'
import { api } from '../api.js'
import { shortDate } from '../format.js'
import { CheckIcon } from './Icons.jsx'
import { useToast } from './Toast.jsx'

export default function Poll({ post, onChange }) {
  const toast = useToast()
  const [busy, setBusy] = useState(false)
  const poll = post.poll
  if (!poll) return null
  const max = Math.max(1, poll.voters)

  const choose = async (optionId) => {
    if (poll.closed || busy) return
    setBusy(true)
    try {
      const updated = poll.myOptionId === optionId ? await api.unvote(post.id) : await api.vote(post.id, optionId)
      onChange?.(updated)
    } catch (e) {
      toast(e.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="poll" onClick={(e) => e.stopPropagation()}>
      {poll.options.map((o) => {
        const mine = poll.myOptionId === o.id
        const pct = Math.round((o.votes / max) * 100)
        return (
          <button key={o.id} className={`poll-option ${mine ? 'mine' : ''}`} onClick={() => choose(o.id)}
            disabled={poll.closed} aria-pressed={mine}>
            <span className="poll-bar" style={{ width: `${pct}%` }} />
            <span className="poll-text">{mine && <CheckIcon width={16} height={16} />}{o.text}{mine && <span className="sr-only"> (내 선택)</span>}</span>
            <span className="poll-count">{o.votes}명</span>
          </button>
        )
      })}
      <span className="small muted">
        {poll.voters}명 참여
        {poll.deadline && ` · ${poll.closed ? '마감됨' : `${shortDate(poll.deadline)} 마감`}`}
        {!poll.deadline && poll.closed && ' · 마감됨'}
      </span>
    </div>
  )
}
