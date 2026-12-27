import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api.js'
import KakaoSend from '../components/KakaoSend.jsx'
import EventSections from '../components/EventSections.jsx'
import Comments from '../components/Comments.jsx'
import { CopyIcon, MoreIcon } from '../components/Icons.jsx'
import ImageCarousel from '../components/ImageCarousel.jsx'
import Poll from '../components/Poll.jsx'
import RichText from '../components/RichText.jsx'
import PostMenu from '../components/PostMenu.jsx'
import { SheetAction } from '../components/Sheet.jsx'
import { copyText, useToast } from '../components/Toast.jsx'
import TopBar from '../components/TopBar.jsx'
import { inviteUrl, monthDay, roleLabel, shortDate } from '../format.js'

export function NoticeBody({ post, setPost, group }) {
  const toast = useToast()
  return (
    <>
      <div className="col gap-8 pad-x">
        <span className="text-12 muted">
          {post.archived ? '지난 일정' : post.pinned ? '고정 공지' : '공지'} · {roleLabel(post.author.role) || ''} {post.author.user.name} · {monthDay(post.createdAt)}
        </span>
        <h2 className="notice-title">{post.title}</h2>
        {post.body && <RichText className="text-15 lh-16" text={post.body} />}
      </div>
      {post.images.length > 0 && <ImageCarousel urls={post.images} />}

      <EventSections post={post} setPost={setPost} />

      {post.poll && (
        <section className="pad-x col gap-8">
          <h3 className="h2">투표</h3>
          <Poll post={post} onChange={setPost} />
        </section>
      )}

      <KakaoSend key={post.id} post={post} />

      {group?.inviteCode && !post.archived && !group.ended && (
        <div className="pad-x">
          <button className="btn ghost full" onClick={async () => (await copyText(inviteUrl(group.inviteCode))) && toast('초대 링크를 복사했어요.')}>
            <CopyIcon width={18} height={18} />초대 링크 복사
          </button>
        </div>
      )}
    </>
  )
}

export default function NoticePage() {
  const { id, noticeId } = useParams()
  const gid = Number(id)
  const navigate = useNavigate()
  const toast = useToast()
  const [group, setGroup] = useState(null)
  const [list, setList] = useState(null)
  const [post, setPost] = useState(null)
  const [menu, setMenu] = useState(false)

  useEffect(() => {
    api.group(gid).then(setGroup).catch(() => {})
    api.notices(gid, false).then(setList).catch(() => setList([]))
  }, [gid])

  const selectedId = noticeId ? Number(noticeId) : list?.[0]?.id
  useEffect(() => {
    if (!selectedId) return
    api.post(selectedId).then(setPost).catch((e) => toast(e.message))
  }, [selectedId, toast])

  const updateLocal = (p) => {
    setPost(p)
    setList((l) => l?.map((x) => (x.id === p.id ? p : x)))
  }

  const togglePin = async () => {
    setMenu(false)
    try { updateLocal(await api.updatePost(post.id, { pinned: !post.pinned })) } catch (e) { toast(e.message) }
  }

  return (
    <div className="page">
      <TopBar title="공지" to={`/g/${gid}`}
        right={post?.canEdit && <button className="icon-btn" aria-label="공지 메뉴" onClick={() => setMenu(true)}><MoreIcon /></button>} />
      {list?.length > 1 && (
        <div className="chips scroll" role="tablist" aria-label="공지 목록">
          {list.map((n) => (
            <button key={n.id} role="tab" aria-selected={n.id === selectedId} className={`chip ${n.id === selectedId ? 'on' : ''}`}
              onClick={() => navigate(`/g/${gid}/notice/${n.id}`, { replace: true })}>
              {n.eventAt ? `${shortDate(n.eventAt).split(' ')[0]} 일정` : n.title}
            </button>
          ))}
        </div>
      )}
      {list?.length === 0 && (
        <div className="empty-page">
          아직 공지가 없어요.
          <Link to={`/g/${gid}/notices/past`} className="link text-14">지난 일정 보기</Link>
        </div>
      )}
      {post && (
        <main className="col gap-16 notice-main">
          <NoticeBody post={post} setPost={updateLocal} group={group} />
          <Comments key={post.id} postId={post.id} group={group} groupId={gid} canWrite={!group?.ended} />
          <Link to={`/g/${gid}/notices/past`} className="pad-x text-14 link">지난 일정 보기</Link>
        </main>
      )}
      {post && (
        <PostMenu post={post} open={menu} onClose={() => setMenu(false)} onDeleted={() => navigate(`/g/${gid}`, { replace: true })}>
          <SheetAction onClick={togglePin}>{post.pinned ? '고정 해제' : '맨 위에 고정'}</SheetAction>
        </PostMenu>
      )}
    </div>
  )
}

