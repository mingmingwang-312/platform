import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { api } from '../api.js'
import Drawer from '../components/Drawer.jsx'
import { BellIcon, ChevronIcon, CopyIcon, HomeIcon, LeaveIcon, LinkIcon, MegaphoneIcon, MenuIcon, MoreIcon, PencilIcon, PlusIcon, SettingsIcon, TrashIcon, UserIcon, UsersIcon, CalendarIcon } from '../components/Icons.jsx'
import MeetupMenu from '../components/MeetupMenu.jsx'
import MeetupRow from '../components/MeetupRow.jsx'
import PostCard from '../components/PostCard.jsx'
import PostMenu from '../components/PostMenu.jsx'
import Sheet, { SheetAction } from '../components/Sheet.jsx'
import { copyText, useToast } from '../components/Toast.jsx'
import { inviteUrl, shortEvent } from '../format.js'
import { PushBanner } from '../components/PushPrompt.jsx'

const FILTERS = [
  { key: '', label: '전체' },
  { key: 'notice', label: '공지' },
  { key: 'post', label: '게시글' },
]
const BOARD_FILTERS = [FILTERS[0], { key: 'meetup', label: '소모임' }, ...FILTERS.slice(1)]
const SLIDE_MS = 3500

export function noticeLine(n) {
  if (!n.eventAt) return n.title
  return [shortEvent(n.eventAt), n.placeName, n.going != null ? `참석 ${n.going}명` : null].filter(Boolean).join(' · ')
}

const reducedMotion = () => typeof matchMedia !== 'undefined' && matchMedia('(prefers-reduced-motion: reduce)').matches

/**
 * 상단 공지 띠. 오른쪽에서 왼쪽으로 밀려나며 다음 공지가 나온다(공지가 1개여도 같은 공지가 다시 들어온다).
 * 기기에서 '움직임 줄이기'를 켜 두면 밀지 않고 서서히 나타나며 바뀐다.
 */
function NoticeTicker({ gid, notices }) {
  const [step, setStep] = useState(0)
  const [animate, setAnimate] = useState(true)
  const [paused, setPaused] = useState(false)
  const count = notices.length
  const fade = reducedMotion()
  useEffect(() => { setStep(0) }, [count])
  useEffect(() => {
    if (paused) return
    const t = setInterval(() => setStep((i) => i + 1), SLIDE_MS)
    return () => clearInterval(t)
  }, [count, paused, fade])
  // 맨 끝(첫 공지 복사본)에 닿으면 애니메이션 없이 처음으로 되돌린다.
  const onEnd = (e) => {
    if (e.target === e.currentTarget && !fade && step >= count) {
      setAnimate(false)
      setStep(0)
    }
  }
  useEffect(() => {
    if (animate) return
    const id = requestAnimationFrame(() => requestAnimationFrame(() => setAnimate(true)))
    return () => cancelAnimationFrame(id)
  }, [animate])
  const index = step % count
  const current = notices[index]
  return (
    <Link to={`/g/${gid}/notice/${current.id}`} className="notice-bar" aria-label={`공지 열기: ${current.title}`}
      onPointerEnter={(e) => e.pointerType === 'mouse' && setPaused(true)} onPointerLeave={() => setPaused(false)}>
      <span className="notice-tag"><MegaphoneIcon width={16} height={16} />공지</span>
      <span className="notice-window">
        {fade ? (
          <span key={step} className="notice-slide notice-fade">
            <span className="ellipsis notice-text">{noticeLine(current)}</span>
          </span>
        ) : (
          <span className={`notice-track ${animate ? '' : 'no-anim'}`} style={{ transform: `translateX(-${step * 100}%)` }} onTransitionEnd={onEnd}>
            {[...notices, notices[0]].map((n, i) => (
              <span key={`${n.id}-${i}`} className="notice-slide" aria-hidden={i !== step}>
                <span className="ellipsis notice-text">{noticeLine(n)}</span>
              </span>
            ))}
          </span>
        )}
      </span>
      {count > 1 && <span className="notice-count tabular">{index + 1}/{count}</span>}
    </Link>
  )
}

export default function GroupPage() {
  const { id } = useParams()
  const gid = Number(id)
  const navigate = useNavigate()
  const toast = useToast()
  const [params, setParams] = useSearchParams()
  const [group, setGroup] = useState(null)
  const [posts, setPosts] = useState(null)
  const [meetups, setMeetups] = useState([]) // 게시판 방에서만 채워진다
  const [pickedMeetup, setPickedMeetup] = useState(null)
  const [showPast, setShowPast] = useState(false)
  const [writeMenu, setWriteMenu] = useState(false)
  const [filter, setFilter] = useState('')
  const [drawer, setDrawer] = useState(false)
  const [menu, setMenu] = useState(false)
  const [picked, setPicked] = useState(null) // 피드에서 메뉴를 연 글
  const [postMenu, setPostMenu] = useState(false)
  const [error, setError] = useState('')
  const [unread, setUnread] = useState(0)
  const [scrolled, setScrolled] = useState(false)
  const inviteOpen = params.get('invite') === '1'

  const load = useCallback(() => {
    api.group(gid).then(setGroup).catch((e) => setError(e.message))
  }, [gid])

  useEffect(() => {
    setGroup(null)
    setPosts(null)
    setMeetups([])
    setFilter('')
    setError('')
    load()
    api.readGroup(gid).catch(() => {})
    api.unread().then((u) => setUnread((u.notifications ?? 0) + (u.messages ?? 0))).catch(() => {})
  }, [gid, load])

  const isBoard = !!group?.board
  useEffect(() => {
    if (isBoard) api.meetups(gid).then(setMeetups).catch(() => {})
  }, [gid, isBoard])

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 4)
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
  }, [])

  useEffect(() => {
    setPosts(null)
    if (filter === 'meetup') return
    api.feed(gid, filter).then(setPosts).catch(() => setPosts([]))
  }, [gid, filter])

  const updatePost = (p) => setPosts((list) => list.map((x) => (x.id === p.id ? p : x)))

  const removed = (p) => {
    setPicked(null)
    setPosts((list) => list?.filter((x) => x.id !== p.id))
    load() // 상단 공지 띠도 새로 맞춘다
  }

  const copyInvite = async () => {
    if (await copyText(inviteUrl(group.inviteCode))) toast('초대 링크를 복사했어요. 단톡방에 붙여 넣으세요.')
  }

  const act = async (fn, done) => {
    setMenu(false)
    try {
      await fn()
      done?.()
    } catch (e) {
      toast(e.message)
    }
  }

  if (error) {
    return (
      <div className="page">
        <header className="appbar"><button className="icon-btn" aria-label="모임 목록 열기" onClick={() => setDrawer(true)}><MenuIcon /></button></header>
        <div className="empty-page">{error}<Link to="/" className="btn ghost">내 모임으로</Link></div>
        <Drawer open={drawer} onClose={() => setDrawer(false)} currentId={gid} />
      </div>
    )
  }
  if (!group) return <div className="page"><div className="loading" /></div>

  const manager = group.myRole === 'OWNER' || group.myRole === 'MANAGER'
  const owner = group.myRole === 'OWNER'
  const notices = group.notices ?? []
  const first = notices[0]
  const openMeetups = meetups.filter((m) => !m.past)
  const pastMeetups = meetups.filter((m) => m.past)
  // 날짜가 가까운 소모임부터, 날짜가 없으면 뒤에
  const upcoming = [...openMeetups].sort((a, b) => (a.eventAt ?? '9999').localeCompare(b.eventAt ?? '9999'))
  // 전체 탭: 소모임과 글을 올린 순서대로 섞는다
  const feed = [
    ...(posts ?? []).map((p) => ({ key: `p${p.id}`, at: p.createdAt, post: p })),
    ...(filter === '' && posts ? openMeetups.map((m) => ({ key: `m${m.id}`, at: m.createdAt, meetup: m })) : []),
  ].sort((a, b) => new Date(b.at) - new Date(a.at))
  const pickFilter = (key) => {
    setFilter(key)
    if (window.scrollY > 0) window.scrollTo({ top: 0, behavior: reducedMotion() ? 'auto' : 'smooth' })
  }

  return (
    <div className="page group">
      <div className={`group-top ${scrolled ? 'scrolled' : ''}`}>
        <header className="group-head">
          <button className="icon-btn" aria-label="모임 목록 열기" onClick={() => setDrawer(true)}><MenuIcon /></button>
          <div className="group-title">
            <h1 className="ellipsis">{group.name}</h1>
            <span className="ellipsis">{group.boardName && `${group.boardName}의 소모임 · `}멤버 {group.memberCount}명</span>
          </div>
          <Link to="/notifications" className="icon-btn rel" aria-label={unread > 0 ? `알림 ${unread}개` : '알림'}>
            <BellIcon />
            {unread > 0 && <span className="dot" />}
          </Link>
        </header>

        {group.ended && <div className="ended-bar">끝난 모임이에요. 기록은 계속 볼 수 있어요.</div>}

        {first ? (
          <NoticeTicker gid={gid} notices={notices} />
        ) : manager && !group.ended ? (
          <Link to={`/g/${gid}/write?type=NOTICE`} className="notice-bar empty">
            <span className="notice-tag"><MegaphoneIcon width={16} height={16} />공지</span>
            <span className="grow text-14">다음 일정을 공지로 올려 보세요</span>
            <ChevronIcon width={16} height={16} className="notice-ink" />
          </Link>
        ) : (
          <Link to={`/g/${gid}/notice`} className="notice-bar empty">
            <span className="notice-tag"><MegaphoneIcon width={16} height={16} />공지</span>
            <span className="grow text-14">진행 중인 공지가 없어요</span>
          </Link>
        )}

        <div className="tabs" role="tablist" aria-label="글 보기">
          {(isBoard ? BOARD_FILTERS : FILTERS).map((f) => (
            <button key={f.key} role="tab" aria-selected={filter === f.key} className={`tab ${filter === f.key ? 'on' : ''}`} onClick={() => pickFilter(f.key)}>
              {f.label}
            </button>
          ))}
        </div>
      </div>

      <main className="feed">
        <PushBanner />
        {filter === 'meetup' && (
          <>
            {upcoming.length === 0 && <div className="empty-feed">진행 중인 소모임이 없어요. 연필 버튼으로 열어 보세요.</div>}
            {upcoming.map((m) => <MeetupRow key={m.id} m={m} onMenu={setPickedMeetup} />)}
            {pastMeetups.length > 0 && (
              <button className="past-meetups" aria-expanded={showPast} onClick={() => setShowPast(!showPast)}>
                지난 소모임 {pastMeetups.length}개<ChevronIcon width={18} height={18} dir={showPast ? 'down' : 'right'} />
              </button>
            )}
            {showPast && pastMeetups.map((m) => <MeetupRow key={m.id} m={m} onMenu={setPickedMeetup} />)}
          </>
        )}
        {posts?.length === 0 && feed.length === 0 && (
          <div className="empty-feed">
            {filter === 'notice' ? '아직 공지가 없어요.' : filter ? '아직 게시글이 없어요.' : '첫 글을 올려 보세요. 사진도 좋아요.'}
          </div>
        )}
        {feed.map(({ key, post, meetup }, i) => meetup ? <MeetupRow key={key} m={meetup} onMenu={setPickedMeetup} /> : <PostCard key={key} post={post} index={i} onChange={updatePost} onMenu={(p) => { setPicked(p); setPostMenu(true) }} />)}
      </main>

      <nav className="bottom-nav" aria-label="모임 메뉴">
        <button className="nav-btn on" aria-label="피드 맨 위로" aria-current="page" onClick={() => window.scrollTo({ top: 0, behavior: reducedMotion() ? 'auto' : 'smooth' })}>
          <HomeIcon />
        </button>
        <Link to={`/g/${gid}/members`} className="nav-btn" aria-label={group.pendingCount > 0 ? `멤버 보기, 승인 대기 ${group.pendingCount}명` : '멤버 보기'}>
          <UsersIcon />
          {group.pendingCount > 0 && <span className="dot" />}
        </Link>
        <button className="nav-btn" aria-label="모임 메뉴" onClick={() => setMenu(true)}><MoreIcon /></button>
        {isBoard && filter === '' ? (
          <button className="nav-btn nav-write" aria-label="소모임 열기 또는 글쓰기" onClick={() => setWriteMenu(true)}><PencilIcon /></button>
        ) : filter === 'meetup' ? (
          <Link to={`/g/${gid}/meetup/new`} className="nav-btn nav-write" aria-label="소모임 열기"><PencilIcon /></Link>
        ) : !group.ended && (
          <Link to={`/g/${gid}/write`} className="nav-btn nav-write" aria-label="글쓰기"><PencilIcon /></Link>
        )}
      </nav>

      <Drawer open={drawer} onClose={() => setDrawer(false)} currentId={gid} />

      {pickedMeetup && (
        <MeetupMenu meetup={pickedMeetup} onClose={() => setPickedMeetup(null)}
          onDeleted={(m) => { setPickedMeetup(null); setMeetups((list) => list.filter((x) => x.id !== m.id)) }} />
      )}
      {picked && <PostMenu key={picked.id} post={picked} open={postMenu} onClose={() => setPostMenu(false)} onDeleted={removed} />}

      <Sheet open={writeMenu} onClose={() => setWriteMenu(false)} title="무엇을 올릴까요?">
        <SheetAction icon={<UsersIcon />} onClick={() => navigate(`/g/${gid}/meetup/new`)}>소모임 열기</SheetAction>
        <SheetAction icon={<PencilIcon />} onClick={() => navigate(`/g/${gid}/write`)}>글쓰기</SheetAction>
      </Sheet>

      <Sheet open={menu} onClose={() => setMenu(false)} title={group.name}>
        {!group.ended && <SheetAction icon={<LinkIcon />} onClick={() => { setMenu(false); setParams({ invite: '1' }) }}>초대 링크</SheetAction>}
        <SheetAction icon={<MegaphoneIcon />} onClick={() => navigate(`/g/${gid}/notice`)}>공지 모아 보기</SheetAction>
        <SheetAction icon={<CalendarIcon />} onClick={() => navigate(`/g/${gid}/notices/past`)}>지난 일정</SheetAction>
        <SheetAction icon={<UserIcon />} onClick={() => navigate(`/me?g=${gid}`)}>이 모임에서 쓸 프로필</SheetAction>
        {manager && !group.ended && <SheetAction icon={<PlusIcon />} onClick={() => navigate(`/g/${gid}/write?type=NOTICE`)}>공지 쓰기</SheetAction>}
        {owner && <SheetAction icon={<SettingsIcon />} onClick={() => navigate(`/g/${gid}/settings`)}>모임 설정</SheetAction>}
        {owner && isBoard && <SheetAction icon={<LinkIcon />} onClick={() => navigate('/links')}>다른 방과 연결</SheetAction>}
        {owner && !group.ended && !isBoard && (
          <SheetAction icon={<CalendarIcon />} onClick={() => confirm('모임을 끝낼까요? 끝난 모임은 지난 모임으로 옮겨지고 새 글을 올릴 수 없어요.') && act(() => api.endGroup(gid), load)}>
            모임 끝내기
          </SheetAction>
        )}
        {owner && group.ended && <SheetAction icon={<CalendarIcon />} onClick={() => act(() => api.reopenGroup(gid), load)}>모임 다시 열기</SheetAction>}
        <SheetAction icon={<LeaveIcon />} danger onClick={() => confirm('이 모임에서 나갈까요? 다음 일정 참석 체크도 지워져요.') && act(() => api.leaveGroup(gid), () => navigate('/', { replace: true }))}>
          모임 나가기
        </SheetAction>
        {owner && (
          <SheetAction icon={<TrashIcon />} danger onClick={() => confirm(`모임을 지울까요? 글과 사진 기록이 모두 지워지고 되돌릴 수 없어요.${isBoard ? ' 여기서 연 소모임은 지워지지 않고 따로 남아요.' : ''}`) && act(() => api.deleteGroup(gid), () => navigate('/', { replace: true }))}>
            모임 지우기
          </SheetAction>
        )}
      </Sheet>

      <Sheet open={inviteOpen && !group.ended} onClose={() => setParams({})} title="초대 링크">
        <div className="col gap-12 pad-sheet">
          <p className="text-14 muted lh">{isBoard ? '단톡방에 이 링크를 올리면 멤버들이 들어와 소모임을 볼 수 있어요.' : '단톡방에 이 링크를 올리면, 링크로 들어온 사람은 다음 일정에 참석으로 체크돼요.'}{group.approvalRequired && ' 방장 승인 후 들어와요.'}</p>
          <div className="invite-url">{inviteUrl(group.inviteCode)}</div>
          <button className="btn primary" onClick={copyInvite}><CopyIcon width={18} height={18} />링크 복사</button>
          {manager && (
            <button className="btn ghost" onClick={() => confirm('새 링크를 만들까요? 예전 링크로는 더 이상 들어올 수 없어요.') && api.rotateInvite(gid).then(setGroup).then(() => toast('새 링크를 만들었어요.'))}>
              새 링크 만들기
            </button>
          )}
        </div>
      </Sheet>
    </div>
  )
}
