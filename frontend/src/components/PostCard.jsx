import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api.js'
import { eventText, roleLabel, timeAgo, shortDate } from '../format.js'
import { CalendarIcon, CommentIcon, HeartIcon, MoreIcon, PinIcon } from './Icons.jsx'
import ImageCarousel from './ImageCarousel.jsx'
import Poll from './Poll.jsx'
import { ProfileAvatar } from './ProfilePeek.jsx'
import RichText from './RichText.jsx'

export function AuthorLine({ author, sub, groupId }) {
  return (
    <div className="author-line">
      <ProfileAvatar user={author.user} role={author.role} groupId={groupId} size={40} />
      <div className="col grow">
        <span className="strong text-15">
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
      <HeartIcon filled={post.liked} /><span>{post.likeCount}</span>
    </button>
  )
}

/** 화면에 들어올 때 한 번 떠오르며 나타나게 한다. */
function useReveal() {
  const ref = useRef(null)
  const [shown, setShown] = useState(() => typeof IntersectionObserver === 'undefined')
  useEffect(() => {
    if (shown) return
    const el = ref.current
    const io = new IntersectionObserver((entries) => {
      if (entries.some((e) => e.isIntersecting)) {
        setShown(true)
        io.disconnect()
      }
    }, { rootMargin: '0px 0px -8% 0px', threshold: 0.08 })
    io.observe(el)
    return () => io.disconnect()
  }, [shown])
  return [ref, shown]
}

export default function PostCard({ post, onChange, onMenu, index = 0 }) {
  const navigate = useNavigate()
  const [ref, shown] = useReveal()
  const notice = post.type === 'NOTICE'
  const open = () => navigate(notice ? `/g/${post.groupId}/notice/${post.id}` : `/p/${post.id}`)
  const deadline = post.poll?.deadline ? ` · ${shortDate(post.poll.deadline).split(' ')[0]} 마감` : ''
  const sub = notice
    ? `${timeAgo(post.createdAt)}${post.archived ? ' · 지난 일정' : ''}`
    : `${timeAgo(post.createdAt)}${post.poll ? ` · 투표${deadline}` : ''}`
  const hasImages = post.images.length > 0
  const actions = (
    <div className="actions">
      <LikeButton post={post} onChange={onChange} />
      <button className="action-btn" onClick={(e) => { e.stopPropagation(); open() }} aria-label={`댓글 ${post.commentCount}`}>
        <CommentIcon /><span>{post.commentCount}</span>
      </button>
    </div>
  )
  return (
    <article ref={ref} className={`post-card reveal ${shown ? 'in' : ''} ${notice ? 'notice-card' : ''}`} onClick={open}
      style={index < 4 ? { transitionDelay: `${index * 70}ms` } : undefined}>
      <div className="pad-x row gap-8">
        <div className="grow min0"><AuthorLine author={post.author} sub={sub} groupId={post.groupId} /></div>
        {notice && <span className="notice-tag">공지</span>}
        {post.canEdit && <button className="icon-btn muted post-more" aria-label={notice ? '공지 메뉴' : '글 메뉴'} onClick={(e) => { e.stopPropagation(); onMenu(post) }}><MoreIcon /></button>}
      </div>
      {(notice || post.eventAt) && (
        <div className="pad-x col gap-8">
          {notice && post.title && <h3 className="post-title">{post.title}</h3>}
          {post.eventAt && (
            <span className="text-14 strong green row gap-4">
              <CalendarIcon width={16} height={16} />
              {[eventText(post.eventAt), post.places[0]?.name, post.attendance ? `참석 ${post.attendance.going}명` : null].filter(Boolean).join(' · ')}
            </span>
          )}
        </div>
      )}
      {hasImages && <div onClick={(e) => e.stopPropagation()}><ImageCarousel urls={post.images} /></div>}
      {hasImages && actions}
      {notice
        ? post.body && <RichText className="pad-x post-body clamp-3" text={post.body} />
        : <RichText className="pad-x post-body" lead={post.title} text={post.body} />}
      {!notice && !post.eventAt && post.places.length > 0 && (
        <span className="pad-x small muted place-chip"><PinIcon width={14} height={14} />{post.places[0].name}</span>
      )}
      {post.poll && <div className="pad-x" onClick={(e) => e.stopPropagation()}><Poll post={post} onChange={onChange} /></div>}
      {!hasImages && actions}
    </article>
  )
}
