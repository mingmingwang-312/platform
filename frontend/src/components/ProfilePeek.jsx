import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { useAuth } from '../auth.jsx'
import { roleLabel } from '../format.js'
import Avatar from './Avatar.jsx'
import { CloseIcon } from './Icons.jsx'

const PeekContext = createContext(() => {})

/** 프로필 아이콘을 누르면 뜨는 작은 창. 닉네임과 한 줄 소개를 보여 준다. */
export function ProfilePeekProvider({ children }) {
  const { user: me } = useAuth()
  const navigate = useNavigate()
  const { pathname } = useLocation()
  const [peek, setPeek] = useState(null) // { user, role, groupId }
  const openerRef = useRef(null)
  const closeRef = useRef(null)
  const dialogRef = useRef(null)

  const open = useCallback((next) => {
    openerRef.current = document.activeElement
    setPeek(next)
  }, [])
  const close = useCallback(() => {
    setPeek(null)
    openerRef.current?.focus?.({ preventScroll: true })
  }, [])

  // 뒤로 가기 등으로 화면이 바뀌면 닫는다.
  useEffect(() => { setPeek(null) }, [pathname])

  useEffect(() => {
    if (!peek) return
    closeRef.current?.focus({ preventScroll: true })
    const onKey = (e) => {
      if (e.key === 'Escape') close()
      if (e.key !== 'Tab') return
      // 창이 떠 있는 동안 포커스가 뒤 화면으로 빠지지 않게 한다.
      const items = [...dialogRef.current.querySelectorAll('button')]
      const last = items[items.length - 1]
      if (e.shiftKey && document.activeElement === items[0]) { e.preventDefault(); last.focus() }
      if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); items[0].focus() }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [peek, close])

  const mine = peek && peek.user.id === me?.id
  const role = peek && roleLabel(peek.role)
  const bio = mine ? me.bio : peek?.user.bio
  return (
    <PeekContext.Provider value={open}>
      {children}
      {peek && (
        <div className="peek-layer">
          <div className="scrim" onClick={close} />
          <section ref={dialogRef} className="peek" role="dialog" aria-modal="true" aria-label={`${peek.user.name} 프로필`}>
            <button ref={closeRef} className="icon-btn muted peek-close" aria-label="닫기" onClick={close}><CloseIcon width={20} height={20} /></button>
            <Avatar user={peek.user} size={76} />
            <div className="peek-name">{peek.user.name}{role && <span className="role-tag">{role}</span>}</div>
            <p className={`peek-bio ${bio ? '' : 'muted'}`}>{bio || '아직 소개가 없어요'}</p>
            {mine && (
              <button className="btn primary full peek-edit" onClick={() => { setPeek(null); navigate(peek.groupId ? `/me?g=${peek.groupId}` : '/me') }}>
                프로필 수정
              </button>
            )}
          </section>
        </div>
      )}
    </PeekContext.Provider>
  )
}

/** 누르면 프로필 창이 뜨는 아이콘. groupId를 주면 '프로필 수정'에서 그 모임의 닉네임도 바꿀 수 있다. */
export function ProfileAvatar({ user, role, groupId, size }) {
  const open = useContext(PeekContext)
  const peek = useMemo(() => ({ user, role, groupId }), [user, role, groupId])
  return (
    <button type="button" className="avatar-btn" aria-label={`${user.name} 프로필 보기`}
      onClick={(e) => { e.stopPropagation(); open(peek) }}>
      <Avatar user={user} size={size} />
    </button>
  )
}
