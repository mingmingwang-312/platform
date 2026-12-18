import { useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api.js'
import { roleLabel, timeAgo, shortDate } from '../format.js'
import Avatar from './Avatar.jsx'
import { CommentIcon, HeartIcon, PinIcon } from './Icons.jsx'
import ImageCarousel from './ImageCarousel.jsx'
import Poll from './Poll.jsx'
import RichText from './RichText.jsx'

export function AuthorLine({ author, sub }) {
  return (
    <div className="author-line">
      <Avatar user={author.user} size={36} />
      <div className="col grow">
        <span className="strong small-14">
          {author.user.name}
          {author.role && author.role !== 'MEMBER' && <span className="role-tag">{roleLabel(author.role)}</span>}
        </span>
        <span className="small muted">{sub}</span>
      </div>
    </div>
  )
}

export function LikeButton({ post, onChange }) {
  const [busy, setBusy] = useState(false)
  const toggle = async (e) => {
    e.stopPropagation()
    if (busy) return
    setBusy(true)
    const next = { ...post, liked: !post.liked, likeCount: post.likeCount + (post.liked ? -1 : 1) }
    onChange(next)
    try {
      post.liked ? await api.unlike(post.id) : await api.like(post.id)
    } catch {
      onChange(post)
    } finally {
      setBusy(false)
    }
  }
  return (
    <button className={`action-btn ${post.liked ? 'liked' : ''}`} onClick={toggle} aria-pressed={post.liked} aria-label={`좋아요 ${post.likeCount}`}>
      <HeartIcon filled={post.liked} />{post.likeCount}
    </button>
  )
}

export default function PostCard({ post, onChange }) {
  const navigate = useNavigate()
  const open = () => navigate(`/p/${post.id}`)
  const isPoll = post.type === 'POLL'
  const sub = isPoll
    ? `${timeAgo(post.createdAt)} · 투표${post.poll?.deadline ? ` · ${shortDate(post.poll.deadline).split(' ')[0]} 마감` : ''}`
    : timeAgo(post.createdAt)
  return (
    <article className="post-card" onClick={open}>
      <div className="pad-x"><AuthorLine author={post.author} sub={sub} /></div>
      {isPoll && <h3 className="pad-x post-title">{post.title}</h3>}
      {post.images.length > 0 && <div onClick={(e) => e.stopPropagation()}><ImageCarousel urls={post.images} /></div>}
      {post.body && <RichText className="pad-x post-body" text={post.body} />}
      {post.places.length > 0 && (
        <span className="pad-x small muted place-chip"><PinIcon width={14} height={14} />{post.places[0].name}</span>
      )}
      {isPoll && <div className="pad-x"><Poll post={post} onChange={onChange} /></div>}
      <div className="pad-x actions">
        <LikeButton post={post} onChange={onChange} />
        <button className="action-btn" onClick={(e) => { e.stopPropagation(); open() }} aria-label={`댓글 ${post.commentCount}`}>
          <CommentIcon />{post.commentCount}
        </button>
      </div>
    </article>
  )
}
