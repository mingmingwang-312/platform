import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { AvatarStack } from '../components/Avatar.jsx'
import Avatar from '../components/Avatar.jsx'
import Drawer from '../components/Drawer.jsx'
import { PushBanner } from '../components/PushPrompt.jsx'
import { RecoveryBanner } from '../components/Recovery.jsx'
import GroupBadge from '../components/GroupBadge.jsx'
import HomeCalendar from '../components/HomeCalendar.jsx'
import { BellIcon, MenuIcon, PlusIcon } from '../components/Icons.jsx'
import { APP_NAME } from '../config.js'
import { LogoWordmark } from '../components/Logo.jsx'
import { dayText, eventText } from '../format.js'
import { KakaoButton } from './StartPage.jsx'

const roleText = { OWNER: '방장', MANAGER: '부방장', MEMBER: '멤버' }

export function GroupCard({ g }) {
  const pending = g.myStatus === 'PENDING'
  const inner = (
    <>
      <div className="row between gap-8">
        <span className="row gap-10 min0"><GroupBadge group={g} /><span className="strong text-17 ellipsis">{g.name}</span></span>
        <span className={`pill ${g.myRole === 'OWNER' || g.myRole === 'MANAGER' ? 'green' : ''}`}>
          {pending ? '승인 대기' : roleText[g.myRole]}
        </span>
      </div>
      <div className="col gap-4 text-14 muted">
        {g.boardName && <span>{g.boardName}의 소모임</span>}
        {g.board && !g.next?.eventAt ? (
          <span>{g.meetupCount > 0 ? `진행 중인 소모임 ${g.meetupCount}개` : '게시판 방'}</span>
        ) : g.next?.eventAt ? (
          <>
            <span>다음 일정 · {eventText(g.next.eventAt)}</span>
            {g.next.placeName && <span>{g.next.placeName}</span>}
          </>
        ) : (
          <span>다음 일정 · 미정</span>
        )}
      </div>
      <div className="row between">
        {g.next?.attendanceEnabled ? (
          <span className="row gap-8">
            <AvatarStack users={[{ color: '#D3EFF0' }, { color: '#C7C4C1' }, { color: '#E3CBBF' }].slice(0, Math.min(3, g.next.going))} />
            <span className="text-14 medium">참석 {g.next.going}{g.capacity ? ` / ${g.capacity}` : ''}명</span>
          </span>
        ) : (
          <span className="text-14 medium">멤버 {g.memberCount}명{g.board ? '' : g.capacity ? ` · 정원 ${g.capacity}명` : ' · 정원 없음'}</span>
        )}
        {g.mentioned ? <span className="pill accent">@나</span> : g.newPosts > 0 && <span className="pill accent">새 글 {g.newPosts}</span>}
      </div>
      {g.pendingCount > 0 && <div className="warn-box">입장 승인 대기 {g.pendingCount}명</div>}
    </>
  )
  return pending ? <div className="group-card dim">{inner}</div> : <Link to={`/g/${g.id}`} className="group-card">{inner}</Link>
}

export default function HomePage() {
  const { user, config } = useAuth()
  const [data, setData] = useState(null)
  const [unread, setUnread] = useState({ notifications: 0, messages: 0 })
  const [drawer, setDrawer] = useState(false)
  const [view, setView] = useState(() => (localStorage.getItem('moim.homeView') === 'calendar' ? 'calendar' : 'list'))
  const pickView = (v) => { setView(v); localStorage.setItem('moim.homeView', v) }

  useEffect(() => {
    api.myGroups().then(setData).catch(() => setData({ active: [], ended: [] }))
    api.unread().then(setUnread).catch(() => {})
  }, [])

  const calendar = view === 'calendar' && data && data.active.length + data.ended.length > 0
  const hasUnread = unread.notifications + unread.messages > 0
  return (
    <div className="page bg-soft">
      <header className="appbar">
        <div className="row gap-4">
          <button className="icon-btn" aria-label="모임 목록 열기" onClick={() => setDrawer(true)}><MenuIcon /></button>
          <span className="appbar-logo"><LogoWordmark height={26} title={APP_NAME} /></span>
        </div>
        <div className="row gap-4">
          <Link to="/notifications" className="icon-btn rel" aria-label={hasUnread ? `알림 ${unread.notifications + unread.messages}개` : '알림'}>
            <BellIcon />
            {hasUnread && <span className="dot" />}
          </Link>
          <Link to="/me" aria-label="내 프로필"><Avatar user={user} size={34} /></Link>
        </div>
      </header>
      <main className="col gap-20 pad-20-16">
        <div className="col gap-4">
          <h1 className="h1">{user.name}님의 모임</h1>
          {data && <p className="text-14 muted">진행 중 {data.active.length}개 · 지난 모임 {data.ended.length}개</p>}
        </div>
        {data?.active.length > 0 && user.guest && <RecoveryBanner />}
        {data?.active.length > 0 && <PushBanner />}
        <Link to="/new" className="btn primary big"><PlusIcon width={20} height={20} />새 모임 만들기</Link>
        {data && data.active.length + data.ended.length > 0 && (
          <div className="segmented" role="group" aria-label="모임 보기 방식">
            <button type="button" aria-pressed={view === 'list'} className={view === 'list' ? 'on' : ''} onClick={() => pickView('list')}>목록</button>
            <button type="button" aria-pressed={view === 'calendar'} className={view === 'calendar' ? 'on' : ''} onClick={() => pickView('calendar')}>달력</button>
          </div>
        )}
        {calendar && <HomeCalendar groups={[...data.active, ...data.ended]} />}
        {data && !calendar && (
          <section className="col gap-10">
            <h2 className="h2">진행 중인 모임</h2>
            {data.active.length === 0 && (
              <div className="empty-card">아직 모임이 없어요.<br />새 모임을 만들거나 받은 초대 링크로 들어가 보세요.</div>
            )}
            {data.active.map((g) => <GroupCard key={g.id} g={g} />)}
          </section>
        )}
        {data?.ended.length > 0 && !calendar && (
          <section className="col gap-10">
            <div className="row between">
              <h2 className="h2">지난 모임</h2>
              <Link to="/past" className="text-13 link">전체 보기</Link>
            </div>
            <div className="list-card">
              {data.ended.slice(0, 3).map((g) => <PastRow key={g.id} g={g} />)}
            </div>
          </section>
        )}
        {user.guest && config.kakaoLogin && (
          <div className="guest-banner">
            <div className="grow text-13 muted lh">게스트로 이용 중이에요. 카카오로 로그인하면 프로필이 자동으로 채워지고 다른 기기에서도 내 모임을 볼 수 있어요.</div>
            <KakaoButton>카카오 로그인</KakaoButton>
          </div>
        )}
      </main>
      <Drawer open={drawer} onClose={() => setDrawer(false)} />
    </div>
  )
}

export function PastRow({ g }) {
  return (
    <Link to={`/g/${g.id}`} className="past-row">
      <div className="col gap-2 min0">
        <span className="text-15 medium ellipsis">{g.name}</span>
        <span className="text-13 muted">{g.endedAt ? dayText(g.endedAt) : ''} · 만든 사람 {g.owner.name} · {g.memberCount}명 참여</span>
      </div>
      <span className="text-12 muted">종료</span>
    </Link>
  )
}
