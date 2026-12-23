import { useEffect, useState } from 'react'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { KakaoButton } from '../pages/StartPage.jsx'
import { useToast } from './Toast.jsx'

/** 알림 화면의 '카카오톡 메시지' 설정 줄. 서버에서 이 기능을 켜 두지 않았으면 보이지 않는다. */
export function KakaoMessageSetting() {
  const { user, startKakaoMessage } = useAuth()
  const toast = useToast()
  const [status, setStatus] = useState(null)
  const [friends, setFriends] = useState(null)
  const [busy, setBusy] = useState(false)
  const [want, setWant] = useState(null) // 스위치를 누르는 즉시 보여 줄 상태
  const [consentUrl, setConsentUrl] = useState(null)
  useEffect(() => {
    const load = () => api.kakaoMessage().then(setStatus).catch(() => {})
    load()
    // 카카오 화면에서 '뒤로'로 돌아오면 이 화면이 그대로 되살아난다. 켜지지 않았으니 스위치를 되돌린다.
    const onShow = (e) => { if (e.persisted) { setWant(null); setBusy(false); load() } }
    window.addEventListener('pageshow', onShow)
    return () => window.removeEventListener('pageshow', onShow)
  }, [])
  // 켤 때 바로 카카오 화면으로 넘어가도록 주소를 미리 받아 둔다.
  const needUrl = Boolean(status?.available && !user.guest && (!status.on || status.expired))
  useEffect(() => {
    if (needUrl) api.kakaoMessageUrl(`${window.location.origin}/auth/kakao`).then((r) => setConsentUrl(r.url)).catch(() => {})
  }, [needUrl])
  if (!status?.available) return null

  const run = async (fn) => {
    setBusy(true)
    try { await fn() } catch (e) { toast(e.message) }
    setBusy(false)
  }
  const turnOn = async () => {
    setBusy(true)
    setWant(true)
    try {
      await startKakaoMessage('/notifications', consentUrl) // 곧 카카오 화면으로 넘어간다
    } catch (e) {
      toast(e.message)
      setWant(null)
      setBusy(false)
    }
  }
  const turnOff = async () => {
    setWant(false)
    await run(async () => {
      await api.kakaoMessageOff()
      setStatus({ ...status, on: false, expired: false })
      setFriends(null)
    })
    setWant(null)
  }
  const showFriends = () => run(async () => {
    try {
      setFriends(await api.kakaoMessageFriends())
    } catch (e) {
      setStatus(await api.kakaoMessage().catch(() => status)) // 연결이 끊긴 게 드러났으면 '다시 연결하기'를 보여 준다
      throw e
    }
  })

  return (
    <div className="push-setting">
      <label className="toggle-row">
        <span className="col">
          <span className="text-15">카카오톡 메시지</span>
          <span className="text-12 muted">서로 켠 카톡 친구에게 공지와 글을 골라 보내요</span>
        </span>
        <input
          type="checkbox"
          className="switch"
          checked={want ?? status.on}
          disabled={busy || user.guest}
          onChange={(e) => (e.target.checked ? turnOn() : turnOff())}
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
          <p className="text-13 muted lh">내가 쓴 공지나 글에서 '카톡으로 보내기'를 누르고 받을 친구를 고르세요. 자동으로는 가지 않아요.</p>
          {status.expired ? (
            <>
              <p className="text-13 lh">카카오 연결이 끊겨서 카톡을 보낼 수 없어요. 받는 건 그대로예요.</p>
              <button className="btn primary mini" disabled={busy} onClick={turnOn}>다시 연결하기</button>
            </>
          ) : (
            <>
              {friends === null
                ? <button className="btn ghost mini" disabled={busy} onClick={showFriends}>카톡을 보낼 수 있는 친구 보기</button>
                : <p className="text-13 lh">{friends.length > 0
                  ? `보낼 수 있는 친구: ${friends.map((f) => f.name).join(', ')}`
                  : '아직 보낼 수 있는 친구가 없어요. 카톡 친구가 Gruping에서 카카오톡 메시지를 켜면 여기에 보여요.'}</p>}
            </>
          )}
        </div>
      )}
    </div>
  )
}
