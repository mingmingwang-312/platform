import { Link, NavLink } from 'react-router'
import { useAuth } from '../auth.jsx'
import Avatar from './Avatar.jsx'
import { HomeIcon, PlusIcon, SearchIcon } from './Icons.jsx'

export default function NavBar() {
  const { user } = useAuth()
  return (
    <header className="navbar">
      <div className="navbar-inner">
        <Link to="/" className="logo">Snapfeed</Link>
        <nav className="nav-links">
          <NavLink to="/" end title="홈"><HomeIcon /><span>홈</span></NavLink>
          <NavLink to="/search" title="검색"><SearchIcon /><span>검색</span></NavLink>
          {user ? (
            <>
              <NavLink to="/new" title="새 게시물"><PlusIcon /><span>만들기</span></NavLink>
              <NavLink to={`/u/${user.username}`} title="내 프로필" className="nav-profile">
                <Avatar user={user} size={26} /><span>프로필</span>
              </NavLink>
            </>
          ) : (
            <Link to="/login" className="btn btn-primary btn-sm">로그인</Link>
          )}
        </nav>
      </div>
    </header>
  )
}
