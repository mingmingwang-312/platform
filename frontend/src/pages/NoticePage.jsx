import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../api.js'
import { AvatarStack } from '../components/Avatar.jsx'
import KakaoSend from '../components/KakaoSend.jsx'
import Companions from '../components/Companions.jsx'
import FeeCard from '../components/FeeCard.jsx'
import Comments from '../components/Comments.jsx'
import { CopyIcon, MoreIcon, PinIcon } from '../components/Icons.jsx'
import ImageCarousel from '../components/ImageCarousel.jsx'
import Poll from '../components/Poll.jsx'
import RichText from '../components/RichText.jsx'
import Sheet, { SheetAction } from '../components/Sheet.jsx'
import { copyText, useToast } from '../components/Toast.jsx'
import TopBar from '../components/TopBar.jsx'
import { eventText, inviteUrl, mapSearchUrl, monthDay, roleLabel, shortDate } from '../format.js'

export function NoticeBody({ post, setPost, group }) {
  const toast = useToast()
  const [attendees, setAttendees] = useState([])
  const [busy, setBusy] = useState(false)
  const a = post.attendance

  useEffect(() => {
    if (!a) return
    api.attendance(post.id).then((d) => setAttendees(d.going.map((x) => x.user))).catch(() => {})
  }, [post.id, a?.going]) // eslint-disable-line react-hooks/exhaustive-deps

  const attend = async (status) => {
    if (busy) return
    setBusy(true)
    try {
      setPost(await api.attend(post.id, a.myStatus === status ? null : status))
    } catch (e) {
      toast(e.message)
    } finally {
      setBusy(false)
    }
  }

  const copyAddress = async (p) => {
    if (await copyText(p.address || p.name)) toast('주소를 복사했어요.')
  }

  const full = a?.capacity != null && a.going >= a.capacity && a.myStatus !== 'GOING'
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

      {post.eventAt && (
        <section className="place-card" aria-label="일정과 장소">
          <div className="col gap-4">
            <span className="text-13 strong green">{post.places[0]?.label ? `${post.places[0].label} · ` : ''}{eventText(post.eventAt)}{post.places[0]?.time ? ` ~ ${post.places[0].time}` : ''}</span>
            {post.places[0] ? (
              <>
                <span className="text-17 strong">{post.places[0].name}</span>
                {post.places[0].address && <span className="text-13 muted">{post.places[0].address}</span>}
                {post.places[0].memo && <span className="text-13 muted">{post.places[0].memo}</span>}
              </>
            ) : <span className="text-15 muted">장소는 정해지면 알려드릴게요</span>}
          </div>
          {post.places[0] && <PlaceButtons place={post.places[0]} onCopy={copyAddress} />}
        </section>
      )}
      {!post.eventAt && post.places[0] && <PlaceSection place={post.places[0]} onCopy={copyAddress} />}
      {post.places.slice(1).map((p, i) => <PlaceSection key={i} place={p} onCopy={copyAddress} />)}

      {a && (
        <section className="attend-card" aria-label="참석 체크">
          <Link to={`/p/${post.id}/attendance`} className="row gap-8 attend-head">
            <AvatarStack users={attendees} />
            <span className="text-15 strong grow">참석 {a.going}{a.capacity ? ` / ${a.capacity}` : ''}명</span>
            <span className="text-13 green">명단 보기</span>
          </Link>
          {a.open ? (
            <div className="row gap-8">
              <button className={`btn attend ${a.myStatus === 'GOING' ? 'on' : ''}`} aria-pressed={a.myStatus === 'GOING'} onClick={() => attend('GOING')} disabled={busy || full}>
                {full ? '정원이 다 찼어요' : '참석해요'}
              </button>
              <button className={`btn attend ${a.myStatus === 'NOT_GOING' ? 'off' : ''}`} aria-pressed={a.myStatus === 'NOT_GOING'} onClick={() => attend('NOT_GOING')} disabled={busy}>
                못 가요
              </button>
            </div>
          ) : (
            <p className="text-13 muted">{a.myStatus === 'GOING' ? '참석했어요' : a.myStatus === 'NOT_GOING' ? '불참했어요' : '참석 체크가 끝났어요'}</p>
          )}
          {a.open && a.myStatus === 'GOING' && <Companions post={post} setPost={setPost} />}
        </section>
      )}

      {post.fee && <FeeCard post={post} setPost={setPost} manager={group?.myRole === 'OWNER' || group?.myRole === 'MANAGER'} />}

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

function PlaceButtons({ place, onCopy }) {
  return (
    <div className="row gap-8">
      <a className="btn small-btn" href={mapSearchUrl(place)} target="_blank" rel="noreferrer"><PinIcon width={16} height={16} />지도·길찾기</a>
      <button className="btn small-btn" onClick={() => onCopy(place)}><CopyIcon width={16} height={16} />주소 복사</button>
    </div>
  )
}

function PlaceSection({ place, onCopy }) {
  return (
    <section className="place-card second" aria-label={`${place.label ?? ''} 장소`}>
      <div className="col gap-4">
        <span className="text-13 strong">{[place.label, place.time && `${place.time}부터`].filter(Boolean).join(' · ') || '장소'}</span>
        <span className="text-15 strong">{place.name}</span>
        {place.address && <span className="text-13 muted">{place.address}</span>}
        {place.memo && <span className="text-13 muted">{place.memo}</span>}
      </div>
      <PlaceButtons place={place} onCopy={onCopy} />
    </section>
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
  const remove = async () => {
    setMenu(false)
    if (!confirm('공지를 지울까요? 참석 체크와 댓글도 같이 지워져요.')) return
    await api.deletePost(post.id).catch((e) => toast(e.message))
    navigate(`/g/${gid}`, { replace: true })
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
      <Sheet open={menu} onClose={() => setMenu(false)} title="공지">
        <SheetAction onClick={() => navigate(`/g/${gid}/write?edit=${post.id}`)}>수정</SheetAction>
        <SheetAction onClick={togglePin}>{post?.pinned ? '고정 해제' : '맨 위에 고정'}</SheetAction>
        <SheetAction danger onClick={remove}>삭제</SheetAction>
      </Sheet>
    </div>
  )
}

