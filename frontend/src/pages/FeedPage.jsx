import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import PostCard from '../components/PostCard.jsx'

export default function FeedPage() {
  const { user } = useAuth()
  const [scope, setScope] = useState('all')
  const [posts, setPosts] = useState([])
  const [cursor, setCursor] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const sentinel = useRef(null)

  const load = useCallback(async (reset) => {
    setLoading(true)
    setError('')
    try {
      const page = await api.feed(scope, reset ? null : cursor)
      setPosts((prev) => (reset ? page.posts : [...prev, ...page.posts]))
      setCursor(page.nextCursor)
    } catch (e) {
      setError(e.message)
    } finally {
      setLoading(false)
    }
  }, [scope, cursor])

  // 탭이 바뀌면 처음부터 다시 불러온다
  useEffect(() => {
    setPosts([])
    setCursor(null)
    load(true)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [scope])

  // 맨 아래에 닿으면 다음 페이지
  useEffect(() => {
    const el = sentinel.current
    if (!el || !cursor) return
    const io = new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting && !loading) load(false)
    }, { rootMargin: '400px' })
    io.observe(el)
    return () => io.disconnect()
  }, [cursor, loading, load])

  const update = (next) => setPosts((list) => list.map((p) => (p.id === next.id ? next : p)))
  const remove = (id) => setPosts((list) => list.filter((p) => p.id !== id))

  return (
    <div className="feed">
      {user && (
        <div className="tabs">
          <button className={scope === 'all' ? 'active' : ''} onClick={() => setScope('all')}>전체</button>
          <button className={scope === 'following' ? 'active' : ''} onClick={() => setScope('following')}>팔로잉</button>
        </div>
      )}
      {!user && (
        <div className="welcome">
          <h1>오늘의 순간을 나눠 보세요</h1>
          <p>사진과 이야기를 올리고, 친구의 소식에 좋아요와 댓글을 남길 수 있어요.</p>
          <div className="row">
            <Link to="/signup" className="btn btn-primary">가입하기</Link>
            <Link to="/login" className="btn btn-ghost">로그인</Link>
          </div>
        </div>
      )}
      {posts.map((post) => (
        <PostCard key={post.id} post={post} onChange={update} onDelete={remove} />
      ))}
      {!loading && !error && posts.length === 0 && (
        <div className="empty">
          {scope === 'following' ? (
            <>
              <p>팔로우한 사람의 게시물이 아직 없어요.</p>
              <Link to="/search" className="btn btn-ghost btn-sm">사람 찾기</Link>
            </>
          ) : (
            <>
              <p>아직 게시물이 없어요. 첫 게시물을 올려 보세요.</p>
              {user && <Link to="/new" className="btn btn-primary btn-sm">새 게시물</Link>}
            </>
          )}
        </div>
      )}
      {error && (
        <div className="empty">
          <p>{error}</p>
          <button className="btn btn-ghost btn-sm" onClick={() => load(posts.length === 0)}>다시 시도</button>
        </div>
      )}
      {loading && <div className="spinner" aria-label="불러오는 중" />}
      <div ref={sentinel} />
    </div>
  )
}
