import { useEffect, useState } from 'react'
import { Route, Routes } from 'react-router'
import { useAuth } from './auth.jsx'
import AdminPage from './pages/AdminPage.jsx'
import AttendancePage from './pages/AttendancePage.jsx'
import CreateGroupPage from './pages/CreateGroupPage.jsx'
import GroupPage from './pages/GroupPage.jsx'
import HomePage from './pages/HomePage.jsx'
import JoinPage from './pages/JoinPage.jsx'
import KakaoCallbackPage from './pages/KakaoCallbackPage.jsx'
import LeavePage from './pages/LeavePage.jsx'
import LinkEditPage from './pages/LinkEditPage.jsx'
import LinksPage from './pages/LinksPage.jsx'
import MeetupPage from './pages/MeetupPage.jsx'
import MembersPage from './pages/MembersPage.jsx'
import MessagesPage from './pages/MessagesPage.jsx'
import NewMeetupPage from './pages/NewMeetupPage.jsx'
import NoticePage from './pages/NoticePage.jsx'
import NotificationsPage from './pages/NotificationsPage.jsx'
import PastGroupsPage from './pages/PastGroupsPage.jsx'
import PastNoticesPage from './pages/PastNoticesPage.jsx'
import PostPage from './pages/PostPage.jsx'
import PrivacyPage from './pages/PrivacyPage.jsx'
import ProfilePage from './pages/ProfilePage.jsx'
import RecoverPage from './pages/RecoverPage.jsx'
import StartPage from './pages/StartPage.jsx'
import WritePage from './pages/WritePage.jsx'

/** 별도 가입 없음: 처음 온 사람은 이름(또는 카카오)만 정하면 바로 쓸 수 있다. */
/** 첫 화면을 불러오는 동안. 서버가 쉬다가 깨어나면 오래 걸릴 수 있어서 잠시 뒤 안내를 보여 준다. */
function AppLoading() {
  const [slow, setSlow] = useState(false)
  useEffect(() => {
    const t = setTimeout(() => setSlow(true), 4000)
    return () => clearTimeout(t)
  }, [])
  return (
    <div className="app">
      <div className="loading" />
      {slow && <p className="loading-note">불러오는 중이에요. 처음 열 때는 조금 걸릴 수 있어요.</p>}
    </div>
  )
}

function NeedUser({ children }) {
  const { user } = useAuth()
  return user ? children : <StartPage />
}

export default function App() {
  const { ready } = useAuth()
  if (!ready) return <AppLoading />
  return (
    <div className="app">
      <Routes>
        <Route path="/" element={<NeedUser><HomePage /></NeedUser>} />
        <Route path="/join/:code" element={<JoinPage />} />
        <Route path="/auth/kakao" element={<KakaoCallbackPage />} />
        <Route path="/r/:code" element={<RecoverPage />} />
        <Route path="/me/leave" element={<LeavePage />} />
        <Route path="/privacy" element={<PrivacyPage />} />
        <Route path="/new" element={<NeedUser><CreateGroupPage /></NeedUser>} />
        <Route path="/past" element={<NeedUser><PastGroupsPage /></NeedUser>} />
        <Route path="/me" element={<NeedUser><ProfilePage /></NeedUser>} />
        <Route path="/admin" element={<NeedUser><AdminPage /></NeedUser>} />
        <Route path="/notifications" element={<NeedUser><NotificationsPage /></NeedUser>} />
        <Route path="/messages" element={<NeedUser><MessagesPage /></NeedUser>} />
        <Route path="/g/:id" element={<NeedUser><GroupPage /></NeedUser>} />
        <Route path="/g/:id/settings" element={<NeedUser><CreateGroupPage edit /></NeedUser>} />
        <Route path="/g/:id/members" element={<NeedUser><MembersPage /></NeedUser>} />
        <Route path="/g/:id/write" element={<NeedUser><WritePage /></NeedUser>} />
        <Route path="/g/:id/meetup/new" element={<NeedUser><NewMeetupPage /></NeedUser>} />
        <Route path="/m/:meetupId" element={<NeedUser><MeetupPage /></NeedUser>} />
        <Route path="/links" element={<NeedUser><LinksPage /></NeedUser>} />
        <Route path="/links/:linkId" element={<NeedUser><LinkEditPage /></NeedUser>} />
        <Route path="/g/:id/notice" element={<NeedUser><NoticePage /></NeedUser>} />
        <Route path="/g/:id/notice/:noticeId" element={<NeedUser><NoticePage /></NeedUser>} />
        <Route path="/g/:id/notices/past" element={<NeedUser><PastNoticesPage /></NeedUser>} />
        <Route path="/p/:postId" element={<NeedUser><PostPage /></NeedUser>} />
        <Route path="/p/:postId/attendance" element={<NeedUser><AttendancePage /></NeedUser>} />
        <Route path="*" element={<div className="empty-page">페이지를 찾을 수 없어요.</div>} />
      </Routes>
    </div>
  )
}
