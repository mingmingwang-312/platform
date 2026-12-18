import { useNavigate } from 'react-router'
import { BackIcon, CloseIcon } from './Icons.jsx'

/** 뒤로/닫기 + 제목 + 오른쪽 버튼. */
export default function TopBar({ title, close, to, right }) {
  const navigate = useNavigate()
  const back = () => (to ? navigate(to) : window.history.length > 1 ? navigate(-1) : navigate('/'))
  return (
    <header className="topbar">
      <button className="icon-btn" aria-label={close ? '닫기' : '뒤로'} onClick={back}>
        {close ? <CloseIcon /> : <BackIcon />}
      </button>
      <h1 className="topbar-title">{title}</h1>
      {right}
    </header>
  )
}
