import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import Avatar from '../components/Avatar.jsx'
import { CommentIcon, GridIcon, HeartIcon, StackIcon } from '../components/Icons.jsx'

export default function ProfilePage() {
  const { username } = useParams()
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const [profile, setProfile] = useState(null)
  const [posts, setPosts] = useState([])
  const [cursor, setCursor] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    setProfile(null)
    setPosts([])
    setError('')
    Promise.all([api.profile(username), api.userPosts(username)])
      .then(([p, page]) => { setProfile(p); setPosts(page.posts); setCursor(page.nextCursor) })
      .catch((e) => setError(e.message))
  }, [username, user?.id])

  const more = async () => {
    const page = await api.userPosts(username, cursor)
    setPosts([...posts, ...page.posts])
    setCursor(page.nextCursor)
  }

  const toggleFollow = async () => {
    if (!user) return navigate('/login')
    const res = profile.followedByMe ? await api.unfollow(username) : await api.follow(username)
    setProfile({ ...profile, followedByMe: res.following, followerCount: res.followerCount })
  }

  if (error) return <p className="empty">{error}</p>
  if (!profile) return <div className="spinner" />

  return (
    <div className="profile">
      <header className="profile-header">
        <Avatar user={profile} size={120} />
        <div className="profile-info">
          <div className="row profile-title">
            <h1>{profile.username}</h1>
            {profile.isMe ? (
              <>
                <Link to="/settings/profile" className="btn btn-ghost btn-sm">프로필 편집</Link>
                <button className="btn btn-ghost btn-sm" onClick={async () => { await logout(); navigate('/') }}>로그아웃</button>
              </>
            ) : (
              <button className={`btn btn-sm ${profile.followedByMe ? 'btn-ghost' : 'btn-primary'}`} onClick={toggleFollow}>
                {profile.followedByMe ? '팔로잉' : '팔로우'}
              </button>
            )}
          </div>
          <ul className="stats">
            <li>게시물 <strong>{profile.postCount}</strong></li>
            <li>팔로워 <strong>{profile.followerCount}</strong></li>
            <li>팔로잉 <strong>{profile.followingCount}</strong></li>
          </ul>
          <p className="strong">{profile.displayName}</p>
          {profile.bio && <p className="pre">{profile.bio}</p>}
        </div>
      </header>
      <div className="profile-tab"><GridIcon width={14} height={14} /> 게시물</div>
      {posts.length === 0 ? (
        <div className="empty">
          <p>{profile.isMe ? '첫 게시물을 올려 보세요.' : '아직 게시물이 없어요.'}</p>
          {profile.isMe && <Link to="/new" className="btn btn-primary btn-sm">새 게시물</Link>}
        </div>
      ) : (
        <div className="grid">
          {posts.map((p) => (
            <Link to={`/p/${p.id}`} key={p.id} className="grid-item">
              {p.imageUrls.length ? <img src={p.imageUrls[0]} alt="" loading="lazy" /> : <div className="grid-text">{p.content}</div>}
              {p.imageUrls.length > 1 && <span className="grid-multi" aria-label="여러 장"><StackIcon width={20} height={20} /></span>}
              <div className="grid-hover">
                <span><HeartIcon filled width={18} height={18} /> {p.likeCount}</span>
                <span><CommentIcon width={18} height={18} /> {p.commentCount}</span>
              </div>
            </Link>
          ))}
        </div>
      )}
      {cursor && <div className="center"><button className="btn btn-ghost btn-sm" onClick={more}>더 보기</button></div>}
    </div>
  )
}
