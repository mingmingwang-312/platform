import { useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import Avatar from '../components/Avatar.jsx'
import TopBar from '../components/TopBar.jsx'
import { useToast } from '../components/Toast.jsx'
import { RecoveryCard } from '../components/Recovery.jsx'
import { KakaoButton } from './StartPage.jsx'

export default function ProfilePage() {
  const { user, setUser, signOut, config } = useAuth()
  const toast = useToast()
  const navigate = useNavigate()
  const [name, setName] = useState(user.name)
  const [busy, setBusy] = useState(false)

  const save = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      const updated = await api.updateMe(name)
      setUser(updated)
      navigate('/', { replace: true })
      toast(`이름을 '${updated.name}'(으)로 바꿨어요.`)
    } catch (err) {
      toast(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="page">
      <TopBar title="내 프로필" />
      <main className="col gap-20 pad-20-16">
        <div className="row gap-12">
          <Avatar user={user} size={56} />
          <div className="col">
            <span className="strong text-17">{user.name}</span>
            <span className="text-13 muted">{user.guest ? '게스트' : '카카오 프로필 연결됨'}</span>
          </div>
        </div>
        <form className="col gap-12" onSubmit={save}>
          <label className="field">
            <span className="field-label">모임에서 보이는 이름</span>
            <input value={name} onChange={(e) => setName(e.target.value)} maxLength={20} />
          </label>
          <button className="btn primary" disabled={busy || !name.trim() || name === user.name}>이름 저장</button>
        </form>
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
      </main>
    </div>
  )
}
