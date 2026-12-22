import { useEffect, useRef, useState } from 'react'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { roleLabel, timeAgo } from '../format.js'
import { CloseIcon } from './Icons.jsx'
import { ProfileAvatar } from './ProfilePeek.jsx'
import RichText from './RichText.jsx'
import { useToast } from './Toast.jsx'

const countAll = (list) => list.reduce((n, c) => n + 1 + (c.replies?.length ?? 0), 0)

function CommentItem({ c, groupId, reply, canWrite, onReply, onRemove, children }) {
  return (
    <div className={`comment ${reply ? 'reply' : ''}`}>
      <ProfileAvatar user={c.author.user} role={c.author.role} groupId={groupId} size={reply ? 26 : 32} />
      <div className="col grow gap-2">
        <span className="text-13">
          <span className="strong">{c.author.user.name}</span>
          {c.author.role && c.author.role !== 'MEMBER' && <span className="role-tag">{roleLabel(c.author.role)}</span>}
          <span className="muted"> · {timeAgo(c.createdAt)}</span>
        </span>
        <RichText className="text-14 lh" text={c.body} />
        <div className="comment-meta">
          {canWrite && <button className="text-btn muted text-12 strong" onClick={() => onReply(c)}>답글 달기</button>}
          {c.canDelete && <button className="text-btn muted text-12" onClick={() => onRemove(c)}>삭제</button>}
        </div>
        {children}
      </div>
    </div>
  )
}

export default function Comments({ postId, group, groupId, canWrite = true, onCount }) {
  const { user } = useAuth()
  const toast = useToast()
  const inputRef = useRef()
  const [list, setList] = useState(null)
  const [text, setText] = useState('')
  const [replyTo, setReplyTo] = useState(null) // 답글을 다는 댓글
  const [busy, setBusy] = useState(false)

  useEffect(() => { api.comments(postId).then(setList).catch(() => setList([])) }, [postId])
  useEffect(() => { if (list) onCount?.(countAll(list)) }, [list, onCount])

  const startReply = (c) => {
    setReplyTo(c)
    const tag = c.author.user.id !== user.id ? `@${c.author.user.name} ` : ''
    setText((t) => (t.trim() ? t : tag))
    requestAnimationFrame(() => inputRef.current?.focus())
  }

  const submit = async (e) => {
    e.preventDefault()
    if (!text.trim() || busy) return
    setBusy(true)
    try {
      const c = await api.addComment(postId, text, replyTo?.id)
      setList((l) => c.parentId
        ? l.map((x) => (x.id === c.parentId ? { ...x, replies: [...(x.replies ?? []), c] } : x))
        : [...l, { ...c, replies: [] }])
      setText('')
      setReplyTo(null)
    } catch (err) {
      toast(err.message)
    } finally {
      setBusy(false)
    }
  }

  const remove = async (c) => {
    const hasReplies = !c.parentId && c.replies?.length > 0
    if (!confirm(hasReplies ? '댓글을 지울까요? 달린 답글도 같이 지워져요.' : '댓글을 지울까요?')) return
    try {
      await api.deleteComment(c.id)
    } catch (e) {
      return toast(e.message)
    }
    setList((l) => (c.parentId
      ? l.map((x) => (x.id === c.parentId ? { ...x, replies: x.replies.filter((r) => r.id !== c.id) } : x))
      : l.filter((x) => x.id !== c.id)))
    if (replyTo && (replyTo.id === c.id || replyTo.parentId === c.id)) setReplyTo(null)
  }

  return (
    <section className="comments" aria-label="댓글">
      <h2 className="h2 pad-x">댓글 {list ? countAll(list) : ''}</h2>
      {list?.length === 0 && <p className="pad-x text-14 muted">첫 댓글을 남겨 보세요.</p>}
      {list?.map((c) => (
        <CommentItem key={c.id} c={c} groupId={groupId} canWrite={canWrite} onReply={startReply} onRemove={remove}>
          {c.replies?.length > 0 && (
            <div className="comment-replies">
              {c.replies.map((r) => (
                <CommentItem key={r.id} c={r} groupId={groupId} reply canWrite={canWrite} onReply={startReply} onRemove={remove} />
              ))}
            </div>
          )}
        </CommentItem>
      ))}
      {canWrite && (
        <div>
          {replyTo && (
            <div className="reply-to">
              <span className="grow ellipsis"><span className="strong">{replyTo.author.user.name}</span>님에게 답글 다는 중</span>
              <button className="icon-btn small" aria-label="답글 취소" onClick={() => { setReplyTo(null); setText('') }}><CloseIcon width={14} height={14} /></button>
            </div>
          )}
          <form className="comment-form" onSubmit={submit}>
            <ProfileAvatar user={{ ...user, name: group?.myNickname ?? user.name, bio: group?.myBio ?? user.bio }} role={group?.myRole} groupId={groupId} size={32} />
            <input ref={inputRef} value={text} onChange={(e) => setText(e.target.value)} placeholder={replyTo ? '답글 달기' : '댓글 달기 (@이름으로 태그)'} maxLength={1000} aria-label={replyTo ? '답글' : '댓글'} />
            <button className="text-btn strong green" disabled={!text.trim() || busy}>올리기</button>
          </form>
        </div>
      )}
    </section>
  )
}
