import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { timeAgo } from '../time.js'
import Avatar from './Avatar.jsx'
import ImageCarousel from './ImageCarousel.jsx'
import { CommentIcon, MoreIcon } from './Icons.jsx'
import LikeButton, { useLikeToggle } from './LikeButton.jsx'

export function PostHeader({ post, onChange, onDelete }) {
  const { user } = useAuth()
  const [menuOpen, setMenuOpen] = useState(false)
  const [editing, setEditing] = useState(false)
  const [draft, setDraft] = useState(post.content)
  const [error, setError] = useState('')
  const isMine = user?.id === post.author.id

  const save = async () => {
    try {
      onChange(await api.updatePost(post.id, draft))
      setEditing(false)
    } catch (e) {
      setError(e.message)
    }
  }

  const remove = async () => {
    setMenuOpen(false)
    if (!window.confirm('이 게시물을 삭제할까요? 삭제하면 되돌릴 수 없어요.')) return
    await api.deletePost(post.id)
    onDelete?.(post.id)
  }

  return (
    <>
      <div className="post-header">
        <Link to={`/u/${post.author.username}`} className="post-author">
          <Avatar user={post.author} size={34} />
          <span className="post-author-name">{post.author.username}</span>
        </Link>
        <span className="post-time">· {timeAgo(post.createdAt)}</span>
        {isMine && (
          <div className="menu">
            <button className="icon-btn" onClick={() => setMenuOpen(!menuOpen)} aria-label="게시물 메뉴"><MoreIcon /></button>
            {menuOpen && (
              <div className="menu-pop" onMouseLeave={() => setMenuOpen(false)}>
                <button onClick={() => { setEditing(true); setDraft(post.content); setMenuOpen(false) }}>수정</button>
                <button className="danger" onClick={remove}>삭제</button>
              </div>
            )}
          </div>
        )}
      </div>
      {editing && (
        <div className="post-edit">
          <textarea value={draft} onChange={(e) => setDraft(e.target.value)} rows={3} maxLength={2000} autoFocus />
          {error && <p className="form-error">{error}</p>}
          <div className="row-end">
            <button className="btn btn-ghost btn-sm" onClick={() => setEditing(false)}>취소</button>
            <button className="btn btn-primary btn-sm" onClick={save}>저장</button>
          </div>
        </div>
      )}
    </>
  )
}

export default function PostCard({ post, onChange, onDelete }) {
  const navigate = useNavigate()
  const toggleLike = useLikeToggle(post, onChange)
  const [expanded, setExpanded] = useState(false)
  const long = post.content.length > 120

  return (
    <article className="post-card">
      <PostHeader post={post} onChange={onChange} onDelete={onDelete} />
      <ImageCarousel urls={post.imageUrls} onDoubleClick={() => toggleLike(true)} />
      {!post.imageUrls.length && <p className="post-text-only">{post.content}</p>}
      <div className="post-actions">
        <LikeButton liked={post.likedByMe} onClick={toggleLike} />
        <button className="icon-btn" onClick={() => navigate(`/p/${post.id}`)} aria-label="댓글 보기"><CommentIcon /></button>
      </div>
      <div className="post-body">
        {post.likeCount > 0 && <p className="post-likes">좋아요 {post.likeCount.toLocaleString()}개</p>}
        {post.imageUrls.length > 0 && post.content && (
          <p className="post-caption">
            <Link to={`/u/${post.author.username}`} className="strong">{post.author.username}</Link>{' '}
            {long && !expanded ? (
              <>
                {post.content.slice(0, 120)}…{' '}
                <button className="link-btn" onClick={() => setExpanded(true)}>더 보기</button>
              </>
            ) : (
              post.content
            )}
          </p>
        )}
        {post.commentCount > 0 ? (
          <Link to={`/p/${post.id}`} className="muted">댓글 {post.commentCount}개 모두 보기</Link>
        ) : (
          <Link to={`/p/${post.id}`} className="muted">댓글 달기…</Link>
        )}
      </div>
    </article>
  )
}
