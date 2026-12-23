import { useEffect, useState } from 'react'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { timeAgo } from '../format.js'
import { KakaoButton } from '../pages/StartPage.jsx'
import { useToast } from './Toast.jsx'

/** 알림 화면의 '카카오톡 메시지' 설정 줄. 서버에서 이 기능을 켜 두지 않았으면 보이지 않는다. */
export function KakaoMessageSetting() {
  const { user, startKakaoMessage } = useAuth()
  const toast = useToast()
  const [status, setStatus] = useState(null)
  const [friends, setFriends] = useState(null)
  const [busy, setBusy] = useState(false)
  useEffect(() => { api.kakaoMessage().then(setStatus).catch(() => {}) }, [])
  if (!status?.available) return null

  const run = async (fn) => {
    setBusy(true)
    try { await fn() } catch (e) { toast(e.message) }
    setBusy(false)
  }
  const turnOff = () => run(async () => {
    await api.kakaoMessageOff()
    setStatus({ ...status, on: false, expired: false, lastError: null })
    setFriends(null)
  })
  const showFriends = () => run(async () => {
    try {
      setFriends(await api.kakaoMessageFriends())
    } catch (e) {
      setStatus(await api.kakaoMessage().catch(() => status)) // 연결이 끊긴 게 드러났으면 '다시 연결하기'를 보여 준다
      throw e
    }
  })
  const sendTest = (friend) => run(async () => {
    try {
      setStatus(await api.kakaoMessageTest(friend.id))
      toast(`${friend.name}님에게 시험 카톡을 보냈어요.`)
    } catch (e) {
      setStatus(await api.kakaoMessage().catch(() => status))
      throw e
    }
  })

  return (
    <div className="push-setting">
      <label className="toggle-row">
        <span className="col">
          <span className="text-15">카카오톡 메시지</span>
          <span className="text-12 muted">서로 켠 카톡 친구끼리 공지·태그를 주고받아요</span>
        </span>
        <input
          type="checkbox"
          className="switch"
          checked={status.on}
          disabled={busy || user.guest}
          onChange={(e) => (e.target.checked ? run(startKakaoMessage) : turnOff())}
        />
      </label>
      {user.guest && (
        <div className="push-note col gap-8">
          <p className="text-13 muted lh">카카오를 연결하면 켤 수 있어요.</p>
          <KakaoButton returnTo="/notifications">카카오 연결하기</KakaoButton>
        </div>
      )}
      {status.on && (
        <div className="push-note col gap-8">
          <p className="text-13 muted lh">내가 올린 공지와 태그는 내 이름으로 된 카톡으로 가요.</p>
          {status.expired ? (
            <>
              <p className="text-13 lh">카카오 연결이 끊겨서 카톡을 보낼 수 없어요. 받는 건 그대로예요.</p>
              <button className="btn primary mini" disabled={busy} onClick={() => run(startKakaoMessage)}>다시 연결하기</button>
            </>
          ) : (
            <>
              {status.lastSentAt && <p className="text-13 lh">마지막으로 보낸 카톡: {status.lastSentCount}명, {timeAgo(status.lastSentAt)}</p>}
              {status.lastError && <p className="text-13 lh">지난번 문제: {status.lastError}</p>}
              {friends === null
                ? <button className="btn ghost mini" disabled={busy} onClick={showFriends}>카톡을 보낼 수 있는 친구 보기</button>
                : friends.length === 0
                  ? <p className="text-13 lh">아직 보낼 수 있는 친구가 없어요. 카톡 친구가 Gruping에서 이 알림을 켜면 여기에 보여요.</p>
                  : friends.map((f) => (
                    <div key={f.id} className="row gap-8">
                      <span className="text-14 grow ellipsis">{f.name}</span>
                      <button className="btn ghost mini" disabled={busy} onClick={() => sendTest(f)}>시험 카톡 보내기</button>
                    </div>
                  ))}
            </>
          )}
        </div>
      )}
    </div>
  )
}
