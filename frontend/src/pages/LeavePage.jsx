import { useState } from 'react'
import { Navigate, useNavigate } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { useToast } from '../components/Toast.jsx'
import TopBar from '../components/TopBar.jsx'
import { APP_NAME } from '../config.js'

/** 회원 탈퇴. 카카오로 로그인한 사람은 카카오 화면을 한 번 더 거친 뒤 KakaoCallbackPage에서 마무리한다. */
export default function LeavePage() {
  const { user, startKakaoLeave, clearSession } = useAuth()
  const navigate = useNavigate()
  const toast = useToast()
  const [agreed, setAgreed] = useState(false)
  const [busy, setBusy] = useState(false)
  if (!user) return <Navigate to="/" replace />

  const leave = async () => {
    setBusy(true)
    try {
      if (!user.guest) return await startKakaoLeave() // 곧 카카오 화면으로 넘어간다
      await api.withdraw({})
      await clearSession()
      navigate('/', { replace: true })
      toast('탈퇴했어요. 기록을 모두 지웠어요.')
    } catch (e) {
      toast(e.message)
      setBusy(false)
    }
  }

  return (
    <div className="page">
      <TopBar title="회원 탈퇴" to="/me" />
      <main className="col gap-20 pad-20-16">
        <div className="col gap-4">
          <h2 className="h1">{APP_NAME}에서 탈퇴할까요?</h2>
          <p className="text-14 muted lh">탈퇴하면 아래 내용이 바로 지워지고, 다시 되돌릴 수 없어요.</p>
        </div>
        <ul className="info-card plain-list text-14 lh">
          <li>내 이름, 프로필 사진, 한 줄 소개</li>
          <li>내가 쓴 공지, 글, 사진, 댓글과 거기에 달린 댓글</li>
          <li>참석 체크, 동반인, 투표, 회비 기록</li>
          <li>받은 알림과 메시지, 휴대폰 알림 설정</li>
          {!user.guest && <li>카카오 연결과 동의 내역</li>}
        </ul>
        <div className="hint-box text-13">
          내가 방장인 모임은 부방장이나 먼저 들어온 멤버에게 넘어가요. 나 혼자 있는 모임은 지워져요.
        </div>
        <label className="check"><input type="checkbox" checked={agreed} onChange={(e) => setAgreed(e.target.checked)} />모두 지워지고 되돌릴 수 없다는 것을 확인했어요</label>
        <div className="col gap-8">
          <button className="btn primary big" disabled={!agreed || busy} onClick={leave}>{user.guest ? '탈퇴하기' : '카카오로 확인하고 탈퇴하기'}</button>
          {!user.guest && <p className="text-13 muted lh center">본인 확인과 연결 끊기를 위해 카카오를 한 번 더 거쳐요.</p>}
        </div>
      </main>
    </div>
  )
}
