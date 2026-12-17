import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import Avatar from '../components/Avatar.jsx'
import { PostHeader } from '../components/PostCard.jsx'
import ImageCarousel from '../components/ImageCarousel.jsx'
import LikeButton, { useLikeToggle } from '../components/LikeButton.jsx'
import { timeAgo } from '../time.js'

export default function PostPage() {
  const { id } = useParams()
  const { user } = useAuth()
  const navigate = useNavigate()
  const [post, setPost] = useState(null)
  const [comments, setComments] = useState([])
  const [text, setText] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    setPost(null)
    setError('')
    Promise.all([api.post(id), api.comments(id)])
      .then(([p, c]) => { setPost(p); setComments(c) })
      .catch((e) => setError(e.message))
  }, [id])

  const toggleLike = useLikeToggle(post ?? {}, setPost)

  if (error && !post) return <p className="empty">{error}</p>
  if (!post) return <div className="spinner" />

  const submit = async (e) => {
    e.preventDefault()
    if (!text.trim()) return
    setBusy(true)
    try {
      const c = await api.addComment(post.id, text)
      setComments([...comments, c])
      setPost({ ...post, commentCount: post.commentCount + 1 })
      setText('')
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  const removeComment = async (commentId) => {
    await api.deleteComment(commentId)
    setComments(comments.filter((c) => c.id !== commentId))
    setPost({ ...post, commentCount: post.commentCount - 1 })
  }

  const hasImages = post.imageUrls.length > 0

  return (
    <article className={`card post-detail ${hasImages ? '' : 'no-image'}`}>
      {hasImages && <div className="post-detail-media"><ImageCarousel urls={post.imageUrls} onDoubleClick={() => toggleLike(true)} /></div>}
      <div className="post-detail-side">
        <PostHeader post={post} onChange={setPost} onDelete={() => navigate(`/u/${post.author.username}`)} />
        <div className="comment-list">
          {post.content && (
            <div className="comment">
              <Avatar user={post.author} size={30} />
              <div>
                <p><Link to={`/u/${post.author.username}`} className="strong">{post.author.username}</Link> <span className="pre">{post.content}</span></p>
                <span className="muted small">{timeAgo(post.createdAt)}</span>
              </div>
            </div>
          )}
          {comments.map((c) => (
            <div className="comment" key={c.id}>
              <Avatar user={c.author} size={30} />
              <div>
                <p><Link to={`/u/${c.author.username}`} className="strong">{c.author.username}</Link> <span className="pre">{c.content}</span></p>
                <span className="muted small">
                  {timeAgo(c.createdAt)}
                  {(user?.id === c.author.id || user?.id === post.author.id) && (
                    <> · <button className="link-btn" onClick={() => removeComment(c.id)}>삭제</button></>
                  )}
                </span>
              </div>
            </div>
          ))}
          {comments.length === 0 && <p className="muted small comment-empty">아직 댓글이 없어요. 첫 댓글을 남겨 보세요.</p>}
        </div>
        <div className="post-detail-footer">
          <div className="post-actions"><LikeButton liked={post.likedByMe} onClick={toggleLike} /></div>
          <p className="post-likes">좋아요 {post.likeCount.toLocaleString()}개</p>
          {user ? (
            <form className="comment-form" onSubmit={submit}>
              <input value={text} onChange={(e) => setText(e.target.value)} placeholder="댓글 달기…" maxLength={500} />
              <button className="link-btn strong" disabled={busy || !text.trim()}>게시</button>
            </form>
          ) : (
            <p className="muted small"><Link to="/login">로그인</Link>하고 댓글을 남겨 보세요.</p>
          )}
          {error && <p className="form-error">{error}</p>}
        </div>
      </div>
    </article>
  )
}
