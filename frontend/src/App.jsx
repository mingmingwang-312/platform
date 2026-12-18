import { Route, Routes } from 'react-router'
import { useAuth } from './auth.jsx'
import AttendancePage from './pages/AttendancePage.jsx'
import CreateGroupPage from './pages/CreateGroupPage.jsx'
import GroupPage from './pages/GroupPage.jsx'
import HomePage from './pages/HomePage.jsx'
import JoinPage from './pages/JoinPage.jsx'
import KakaoCallbackPage from './pages/KakaoCallbackPage.jsx'
import MembersPage from './pages/MembersPage.jsx'
import MessagesPage from './pages/MessagesPage.jsx'
import NoticePage from './pages/NoticePage.jsx'
import NotificationsPage from './pages/NotificationsPage.jsx'
import PastGroupsPage from './pages/PastGroupsPage.jsx'
import PastNoticesPage from './pages/PastNoticesPage.jsx'
import PostPage from './pages/PostPage.jsx'
import ProfilePage from './pages/ProfilePage.jsx'
import StartPage from './pages/StartPage.jsx'
import WritePage from './pages/WritePage.jsx'

/** 별도 가입 없음: 처음 온 사람은 이름(또는 카카오)만 정하면 바로 쓸 수 있다. */
function NeedUser({ children }) {
  const { user } = useAuth()
  return user ? children : <StartPage />
}

export default function App() {
  const { ready } = useAuth()
  if (!ready) return <div className="app"><div className="loading" /></div>
  return (
    <div className="app">
      <Routes>
        <Route path="/" element={<NeedUser><HomePage /></NeedUser>} />
        <Route path="/join/:code" element={<JoinPage />} />
        <Route path="/auth/kakao" element={<KakaoCallbackPage />} />
        <Route path="/new" element={<NeedUser><CreateGroupPage /></NeedUser>} />
        <Route path="/past" element={<NeedUser><PastGroupsPage /></NeedUser>} />
        <Route path="/me" element={<NeedUser><ProfilePage /></NeedUser>} />
        <Route path="/notifications" element={<NeedUser><NotificationsPage /></NeedUser>} />
        <Route path="/messages" element={<NeedUser><MessagesPage /></NeedUser>} />
        <Route path="/g/:id" element={<NeedUser><GroupPage /></NeedUser>} />
        <Route path="/g/:id/settings" element={<NeedUser><CreateGroupPage edit /></NeedUser>} />
        <Route path="/g/:id/members" element={<NeedUser><MembersPage /></NeedUser>} />
        <Route path="/g/:id/write" element={<NeedUser><WritePage /></NeedUser>} />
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
