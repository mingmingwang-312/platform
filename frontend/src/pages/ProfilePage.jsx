import { useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import Avatar from '../components/Avatar.jsx'
import { ChevronIcon, LinkIcon, SettingsIcon } from '../components/Icons.jsx'
import TopBar from '../components/TopBar.jsx'
import { useToast } from '../components/Toast.jsx'
import { RecoveryCard } from '../components/Recovery.jsx'
import { KakaoButton } from './StartPage.jsx'

function Field({ label, hint, value, onChange, max, placeholder }) {
  return (
    <label className="field">
      <span className="field-top"><span className="field-label">{label}</span><span className="text-12 muted normal tabular">{value.length}/{max}</span></span>
      <input value={value} onChange={(e) => onChange(e.target.value)} maxLength={max} placeholder={placeholder} />
      <span className="text-12 muted lh normal">{hint}</span>
    </label>
  )
}

export default function ProfilePage() {
  const { user, setUser, signOut, config } = useAuth()
  const toast = useToast()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const gid = Number(params.get('g')) || null // 모임 안에서 들어왔으면 그 모임의 닉네임·소개도 바꾼다
  const [group, setGroup] = useState(null)
  const [name, setName] = useState(user.name)
  const [bio, setBio] = useState(user.bio ?? '')
  const [nickname, setNickname] = useState('')
  const [groupBio, setGroupBio] = useState('')
  const [busy, setBusy] = useState(false)
  const [boards, setBoards] = useState([]) // 내가 방장인 게시판 방
  const [admin, setAdmin] = useState(false) // 서비스 관리자

  useEffect(() => { api.links().then(setBoards).catch(() => {}) }, [])
  useEffect(() => { api.adminMe().then((r) => setAdmin(r.admin)).catch(() => {}) }, [])

  useEffect(() => {
    if (!gid) return
    let stopped = false // 늦게 온 응답이 적던 내용을 덮어쓰지 않게 한다
    api.group(gid).then((g) => {
      if (stopped) return
      setGroup(g)
      setNickname(g.myNickname ?? '')
      setGroupBio(g.myBio ?? '')
    }).catch(() => {})
    return () => { stopped = true }
  }, [gid])

  const groupChanged = !!group && (nickname.trim() !== (group.myNickname ?? '') || groupBio.trim() !== (group.myBio ?? ''))
  const meChanged = name.trim() !== user.name || bio.trim() !== (user.bio ?? '')

  const save = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      if (meChanged) setUser(await api.updateMe({ name, bio }))
      if (groupChanged) await api.setGroupProfile(gid, { nickname, bio: groupBio })
      navigate(group ? `/g/${gid}` : '/', { replace: true })
      toast('프로필을 저장했어요.')
    } catch (err) {
      toast(err.message)
    } finally {
      setBusy(false)
    }
  }

  const shownBio = (group && groupBio.trim()) || bio.trim()
  const shown = { ...user, name: (group && nickname.trim()) || name.trim() || user.name }

  return (
    <div className="page">
      <TopBar title="내 프로필" />
      <main className="col gap-20 pad-20-16">
        <div className="row gap-12">
          <Avatar user={shown} size={56} />
          <div className="col gap-2 min0">
            <span className="strong text-17 ellipsis">{shown.name}</span>
            <span className="text-13 muted">{shownBio || (user.guest ? '게스트' : '카카오 프로필 연결됨')}</span>
          </div>
        </div>
        <form className="col gap-20" onSubmit={save}>
          {group && (
            <section className="col gap-16">
              <h2 className="h2">'{group.name}'에서만 쓰는 프로필</h2>
              <Field label="이 모임 닉네임" value={nickname} onChange={setNickname} max={20} placeholder={name} hint="비워 두면 기본 닉네임이 보여요." />
              <Field label="이 모임 한 줄 소개" value={groupBio} onChange={setGroupBio} max={30} placeholder={bio || '예) 주말마다 볼링 치러 가요'} hint="비워 두면 기본 소개가 보여요." />
            </section>
          )}
          <section className="col gap-16">
            {group && <h2 className="h2 profile-base">기본 프로필</h2>}
            <Field label={group ? '기본 닉네임' : '닉네임'} value={name} onChange={setName} max={20}
              hint={group ? '따로 정하지 않은 모임에서 보여요.' : '모임마다 다르게 쓰려면 모임 메뉴(⋮)에서 정할 수 있어요.'} />
            <Field label={group ? '기본 한 줄 소개' : '한 줄 소개'} value={bio} onChange={setBio} max={30} placeholder="예) 주말마다 볼링 치러 가요"
              hint="내 프로필 아이콘을 누른 사람에게 보여요. 비워 둬도 괜찮아요." />
          </section>
          <button className="btn primary" disabled={busy || !name.trim() || !(meChanged || groupChanged)}>저장</button>
        </form>
        {boards.length > 0 && (
          <Link to="/links" className="list-card member-row">
            <LinkIcon width={20} height={20} />
            <span className="col grow min0"><span className="text-15 strong">내 방 연결</span><span className="text-13 muted">연결한 방끼리 소모임을 서로 보여줘요</span></span>
            <ChevronIcon width={18} height={18} />
          </Link>
        )}
        {admin && (
          <Link to="/admin" className="list-card member-row">
            <SettingsIcon width={20} height={20} />
            <span className="col grow min0"><span className="text-15 strong">방 관리</span><span className="text-13 muted">관리자만 보여요. 전체 방을 보고 지울 수 있어요</span></span>
            <ChevronIcon width={18} height={18} />
          </Link>
        )}
        {user.guest && <RecoveryCard />}
        {user.guest && config.kakaoLogin && (
          <div className="col gap-8">
            <p className="text-13 muted lh">카카오를 연결하면 카카오 프로필 이름과 사진을 쓰고, 다른 기기에서도 내 모임을 볼 수 있어요.</p>
            <KakaoButton returnTo="/me">카카오 연결하기</KakaoButton>
          </div>
        )}
        <button className="btn ghost" onClick={async () => { await signOut(); navigate('/') }}>
          {user.guest ? '이 기기에서 나가기' : '로그아웃'}
        </button>
        {user.guest && <p className="text-12 muted lh">나가기 전에 복구 코드를 챙겨 두세요. 코드가 없으면 이 계정으로 다시 들어올 수 없어요.</p>}
        <div className="row gap-8 center-row">
          <Link to="/privacy" className="text-btn muted text-13 policy-link">개인정보처리방침</Link>
          <Link to="/me/leave" className="text-btn muted text-13 policy-link">회원 탈퇴</Link>
        </div>
      </main>
    </div>
  )
}
