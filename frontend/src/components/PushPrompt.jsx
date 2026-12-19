import { useEffect, useState } from 'react'
import { disablePush, enablePush, hidePrompt, promptHidden, pushState } from '../push.js'
import { BellIcon, CloseIcon } from './Icons.jsx'

const IOS_STEPS = "Safari 아래쪽 공유 버튼을 누르고 '홈 화면에 추가'를 고른 다음, 홈 화면의 Gruping으로 열어 알림을 켜 주세요."
const DENIED = '휴대폰 설정에서 이 앱(또는 브라우저)의 알림을 허용하면 받을 수 있어요.'

function usePush() {
  const [state, setState] = useState(null)
  const [busy, setBusy] = useState(false)
  useEffect(() => { pushState().then(setState).catch(() => setState('unsupported')) }, [])
  const run = (fn) => async () => {
    setBusy(true)
    try { setState(await fn()) } catch { setState(await pushState().catch(() => 'unsupported')) }
    setBusy(false)
  }
  return { state, busy, enable: run(enablePush), disable: run(disablePush) }
}

/** 홈 화면에 보이는 안내 카드. 이미 켰거나, 닫았거나, 지원하지 않는 기기면 보이지 않는다. */
export function PushBanner() {
  const { state, busy, enable } = usePush()
  const [hidden, setHidden] = useState(promptHidden)
  if (hidden || !state || state === 'on' || state === 'unsupported') return null
  const close = () => { hidePrompt(); setHidden(true) }
  return (
    <div className="push-banner">
      <span className="push-banner-icon"><BellIcon width={20} height={20} /></span>
      <div className="col grow gap-4 min0">
        <span className="text-15 medium">
          {state === 'ios-install' ? '홈 화면에 추가하면 공지 알림을 받을 수 있어요' : state === 'denied' ? '알림이 꺼져 있어요' : '공지와 태그를 휴대폰 알림으로 받아 보세요'}
        </span>
        <span className="text-13 muted lh">
          {state === 'ios-install' ? IOS_STEPS : state === 'denied' ? DENIED : '앱을 닫아 둬도 공지가 올라오거나 바뀌고, 누가 나를 태그하면 바로 알려 드려요.'}
        </span>
        {state === 'off' && <button className="btn primary mini push-banner-btn" disabled={busy} onClick={enable}>알림 켜기</button>}
      </div>
      <button className="icon-btn push-banner-close" aria-label="안내 닫기" onClick={close}><CloseIcon width={18} height={18} /></button>
    </div>
  )
}

/** 알림 화면의 '휴대폰 알림' 설정 줄. */
export function PushSetting() {
  const { state, busy, enable, disable } = usePush()
  if (!state) return null
  const note = {
    'ios-install': IOS_STEPS,
    denied: DENIED,
    unsupported: '이 브라우저에서는 휴대폰 알림을 받을 수 없어요. 다른 브라우저(크롬, 사파리 등)로 열어 주세요.',
  }[state]
  return (
    <div className="push-setting">
      <label className="toggle-row">
        <span className="col">
          <span className="text-15">휴대폰 알림</span>
          <span className="text-12 muted">공지, 나를 태그한 글·댓글, 내 댓글의 답글</span>
        </span>
        <input
          type="checkbox"
          className="switch"
          checked={state === 'on'}
          disabled={busy || Boolean(note)}
          onChange={(e) => (e.target.checked ? enable() : disable())}
        />
      </label>
      {note && <p className="push-note text-13 muted lh">{note}</p>}
    </div>
  )
}
