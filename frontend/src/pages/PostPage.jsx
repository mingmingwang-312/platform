import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api.js'
import KakaoSend from '../components/KakaoSend.jsx'
import Comments from '../components/Comments.jsx'
import { MoreIcon, PinIcon, CommentIcon } from '../components/Icons.jsx'
import ImageCarousel from '../components/ImageCarousel.jsx'
import Poll from '../components/Poll.jsx'
import { AuthorLine, LikeButton } from '../components/PostCard.jsx'
import RichText from '../components/RichText.jsx'
import Sheet, { SheetAction } from '../components/Sheet.jsx'
import { useToast } from '../components/Toast.jsx'
import TopBar from '../components/TopBar.jsx'
import { mapSearchUrl, timeAgo } from '../format.js'
import { NoticeBody } from './NoticePage.jsx'

export default function PostPage() {
  const { postId } = useParams()
  const navigate = useNavigate()
  const toast = useToast()
  const [post, setPost] = useState(null)
  const [group, setGroup] = useState(null)
  const [error, setError] = useState('')
  const [menu, setMenu] = useState(false)

  useEffect(() => {
    api.post(postId).then((p) => {
      setPost(p)
      api.group(p.groupId).then(setGroup).catch(() => {})
    }).catch((e) => setError(e.message))
  }, [postId])

  const remove = async () => {
    setMenu(false)
    if (!confirm('글을 지울까요?')) return
    try {
      await api.deletePost(post.id)
      navigate(`/g/${post.groupId}`, { replace: true })
    } catch (e) {
      toast(e.message)
    }
  }

  if (error) return <div className="page"><TopBar title="" /><div className="empty-page">{error}</div></div>
  if (!post) return <div className="page"><TopBar title="" /><div className="loading" /></div>

  const notice = post.type === 'NOTICE'
  return (
    <div className="page">
      <TopBar title={group?.name ?? ''} right={post.canEdit && <button className="icon-btn" aria-label="글 메뉴" onClick={() => setMenu(true)}><MoreIcon /></button>} />
      <main className="col gap-16 post-main">
        {notice ? (
          <NoticeBody post={post} setPost={setPost} group={group} />
        ) : (
          <article className="col gap-10">
            <div className="pad-x"><AuthorLine author={post.author} groupId={post.groupId} sub={`${timeAgo(post.createdAt)}${post.poll ? ' · 투표' : ''}`} /></div>
            {post.title && <h2 className="pad-x post-title">{post.title}</h2>}
            <ImageCarousel urls={post.images} />
            {post.body && <RichText className="pad-x post-body" text={post.body} />}
            {post.places[0] && (
              <a className="pad-x small muted place-chip" href={mapSearchUrl(post.places[0])} target="_blank" rel="noreferrer">
                <PinIcon width={14} height={14} />{post.places[0].name}
              </a>
            )}
            {post.poll && <div className="pad-x"><Poll post={post} onChange={setPost} /></div>}
            <div className="pad-x actions">
              <LikeButton post={post} onChange={setPost} />
              <span className="action-btn"><CommentIcon />{post.commentCount}</span>
            </div>
            <KakaoSend post={post} />
          </article>
        )}
        <Comments postId={post.id} group={group} groupId={post.groupId} canWrite={!group?.ended} />
        {group && <Link to={`/g/${group.id}`} className="pad-x text-14 link">{group.name}(으)로 돌아가기</Link>}
      </main>
      <Sheet open={menu} onClose={() => setMenu(false)} title="글">
        {notice && <SheetAction onClick={() => navigate(`/g/${post.groupId}/write?edit=${post.id}`)}>수정</SheetAction>}
        <SheetAction danger onClick={remove}>삭제</SheetAction>
      </Sheet>
    </div>
  )
}
