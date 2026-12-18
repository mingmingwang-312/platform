import { useEffect, useState } from 'react'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { timeAgo } from '../format.js'
import Avatar from './Avatar.jsx'
import RichText from './RichText.jsx'
import { useToast } from './Toast.jsx'
import { roleLabel } from '../format.js'

export default function Comments({ postId, canWrite = true, onCount }) {
  const { user } = useAuth()
  const toast = useToast()
  const [list, setList] = useState(null)
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => { api.comments(postId).then(setList).catch(() => setList([])) }, [postId])
  useEffect(() => { if (list) onCount?.(list.length) }, [list, onCount])

  const submit = async (e) => {
    e.preventDefault()
    if (!text.trim() || busy) return
    setBusy(true)
    try {
      const c = await api.addComment(postId, text)
      setList((l) => [...l, c])
      setText('')
    } catch (err) {
      toast(err.message)
    } finally {
      setBusy(false)
    }
  }

  const remove = async (id) => {
    if (!confirm('댓글을 지울까요?')) return
    await api.deleteComment(id).catch((e) => toast(e.message))
    setList((l) => l.filter((c) => c.id !== id))
  }

  return (
    <section className="comments" aria-label="댓글">
      <h2 className="h2 pad-x">댓글 {list?.length ?? ''}</h2>
      {list?.length === 0 && <p className="pad-x text-14 muted">첫 댓글을 남겨 보세요.</p>}
      {list?.map((c) => (
        <div key={c.id} className="comment">
          <Avatar user={c.author.user} size={32} />
          <div className="col grow gap-2">
            <span className="text-13">
              <span className="strong">{c.author.user.name}</span>
              {c.author.role && c.author.role !== 'MEMBER' && <span className="role-tag">{roleLabel(c.author.role)}</span>}
              <span className="muted"> · {timeAgo(c.createdAt)}</span>
            </span>
            <RichText className="text-14 lh" text={c.body} />
          </div>
          {c.canDelete && <button className="text-btn muted text-12" onClick={() => remove(c.id)}>삭제</button>}
        </div>
      ))}
      {canWrite && (
        <form className="comment-form" onSubmit={submit}>
          <Avatar user={user} size={32} />
          <input value={text} onChange={(e) => setText(e.target.value)} placeholder="댓글 달기 (@이름으로 태그)" maxLength={1000} aria-label="댓글" />
          <button className="text-btn strong green" disabled={!text.trim() || busy}>올리기</button>
        </form>
      )}
    </section>
  )
}
