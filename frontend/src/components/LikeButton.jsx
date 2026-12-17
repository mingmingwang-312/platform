import { useNavigate } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { HeartIcon } from './Icons.jsx'

/** 좋아요 토글. 화면을 먼저 바꾸고 서버 응답으로 숫자를 맞춘다. */
export function useLikeToggle(post, onChange) {
  const { user } = useAuth()
  const navigate = useNavigate()
  return async (forceLike = false) => {
    if (!user) return navigate('/login')
    if (forceLike && post.likedByMe) return
    const liked = !post.likedByMe
    onChange({ ...post, likedByMe: liked, likeCount: post.likeCount + (liked ? 1 : -1) })
    try {
      const res = liked ? await api.like(post.id) : await api.unlike(post.id)
      onChange({ ...post, likedByMe: res.liked, likeCount: res.likeCount })
    } catch {
      onChange(post)
    }
  }
}

export default function LikeButton({ liked, onClick }) {
  return (
    <button className={`icon-btn like-btn ${liked ? 'liked' : ''}`} onClick={() => onClick()} aria-label={liked ? '좋아요 취소' : '좋아요'} aria-pressed={liked}>
      <HeartIcon filled={liked} />
    </button>
  )
}
