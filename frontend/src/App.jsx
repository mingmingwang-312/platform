import { Navigate, Route, Routes } from 'react-router'
import { useAuth } from './auth.jsx'
import NavBar from './components/NavBar.jsx'
import EditProfilePage from './pages/EditProfilePage.jsx'
import FeedPage from './pages/FeedPage.jsx'
import LoginPage from './pages/LoginPage.jsx'
import NewPostPage from './pages/NewPostPage.jsx'
import PostPage from './pages/PostPage.jsx'
import ProfilePage from './pages/ProfilePage.jsx'
import SearchPage from './pages/SearchPage.jsx'

function RequireAuth({ children }) {
  const { user } = useAuth()
  return user ? children : <Navigate to="/login" replace />
}

export default function App() {
  const { ready } = useAuth()
  if (!ready) return <div className="page-loading" />
  return (
    <>
      <NavBar />
      <main className="container">
        <Routes>
          <Route path="/" element={<FeedPage />} />
          <Route path="/login" element={<LoginPage mode="login" />} />
          <Route path="/signup" element={<LoginPage mode="signup" />} />
          <Route path="/search" element={<SearchPage />} />
          <Route path="/new" element={<RequireAuth><NewPostPage /></RequireAuth>} />
          <Route path="/p/:id" element={<PostPage />} />
          <Route path="/u/:username" element={<ProfilePage />} />
          <Route path="/settings/profile" element={<RequireAuth><EditProfilePage /></RequireAuth>} />
          <Route path="*" element={<p className="empty">페이지를 찾을 수 없어요.</p>} />
        </Routes>
      </main>
    </>
  )
}
