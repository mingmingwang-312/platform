import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api.js'
import { inAppBrowser, isAndroid, openInBrowser } from '../inapp.js'
import { useAuth } from '../auth.jsx'
import { CloseIcon } from './Icons.jsx'
import { copyText, useToast } from './Toast.jsx'

// 게스트 복구 코드: 브라우저 기록이 지워지거나 다른 기기·브라우저로 옮길 때 같은 계정으로 다시 들어오게 해 준다.

const SAVED_KEY = 'moim.recoverySaved'
export const recoverySaved = (userId) => localStorage.getItem(SAVED_KEY) === String(userId)
const markSaved = (userId) => localStorage.setItem(SAVED_KEY, String(userId))

export const formatCode = (code) => (code ? `${code.slice(0, 5)}-${code.slice(5)}` : '')
export const recoveryLink = (code) => `${window.location.origin}/r/${code}`
// 앱 안 브라우저 중 휴대폰 브라우저로 바로 넘길 수 있는 경우(카카오톡·라인, 안드로이드)
const canOpenDirectly = () => {
  const kind = inAppBrowser()
  return kind != null && (['kakao', 'line'].includes(kind) || isAndroid())
}

/** 시작 화면·초대 화면에서 '예전 계정으로 들어오기'. 처음엔 글자 버튼만 보이고 누르면 입력칸이 열린다. */
export function RecoverForm({ onDone }) {
  const { signIn } = useAuth()
  const [open, setOpen] = useState(false)
  const [code, setCode] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  if (!open) {
    return (
      <button type="button" className="text-btn text-14 muted recover-toggle" onClick={() => setOpen(true)}>
        게스트로 쓰던 계정이 있나요? <span className="link medium">복구 코드로 들어오기</span>
      </button>
    )
  }

  const submit = async (e) => {
    e.preventDefault()
    if (!code.trim()) return setError('복구 코드를 적어 주세요.')
    setBusy(true)
    try {
      const res = await api.recover(code)
      markSaved(res.user.id)
      signIn(res)
      onDone?.(res.user)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <form className="col gap-12 recover-form" onSubmit={submit}>
      <label className="field">
        <span className="field-label">복구 코드</span>
        <input value={code} onChange={(e) => { setCode(e.target.value); setError('') }} maxLength={16}
          placeholder="예: ABCDE-23456" autoCapitalize="characters" autoComplete="off" spellCheck={false} autoFocus />
      </label>
      <p className="text-12 muted lh">게스트로 쓰던 기기에서 내 프로필을 열면 복구 코드가 있어요.</p>
      {error && <p className="error">{error}</p>}
      <button className="btn ghost" disabled={busy}>예전 계정으로 들어오기</button>
    </form>
  )
}

/** 프로필 화면의 복구 코드 카드. */
export function RecoveryCard() {
  const { user } = useAuth()
  const toast = useToast()
  const [code, setCode] = useState(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    api.recoveryCode().then((r) => setCode(r.code)).catch(() => {})
  }, [])

  const copy = (text, message) => async () => {
    if (await copyText(text)) {
      markSaved(user.id)
      toast(message)
    } else {
      toast('복사하지 못했어요. 코드를 직접 적어 두세요.')
    }
  }

  const rotate = async () => {
    if (!window.confirm('새 코드로 바꾸면 지금 코드와 링크는 더 이상 쓸 수 없어요. 바꿀까요?')) return
    setBusy(true)
    try {
      const r = await api.rotateRecoveryCode()
      setCode(r.code)
      localStorage.removeItem(SAVED_KEY)
      toast('새 복구 코드를 만들었어요.')
    } catch (e) {
      toast(e.message)
    } finally {
      setBusy(false)
    }
  }

  if (!code) return null
  const link = recoveryLink(code)
  return (
    <section className="recovery-card col gap-12">
      <div className="col gap-4">
        <span className="strong text-15">내 복구 코드</span>
        <span className="text-13 muted lh">
          브라우저 기록이 지워지거나 다른 휴대폰·브라우저에서 열 때, 이 코드나 링크가 있으면 지금 계정으로 다시 들어올 수 있어요.
          다른 사람에게는 보여 주지 마세요.
        </span>
      </div>
      <div className="recovery-code" aria-label="복구 코드">{formatCode(code)}</div>
      <div className="row gap-8">
        <button type="button" className="btn ghost mini grow" onClick={copy(formatCode(code), '복구 코드를 복사했어요.')}>코드 복사</button>
        <button type="button" className="btn ghost mini grow" onClick={copy(link, '복구 링크를 복사했어요. 나에게 보내기 같은 곳에 저장해 두세요.')}>링크 복사</button>
      </div>
      {canOpenDirectly() && (
        <div className="hint-box text-13 col gap-8">
          <span className="lh">앱 안 브라우저에서 열려 있어요. {isAndroid() ? '휴대폰 브라우저' : 'Safari'}로 옮겨도 지금 계정 그대로 이어져요.</span>
          <button type="button" className="btn primary mini" onClick={() => openInBrowser().catch(() => {})}>
            {isAndroid() ? '브라우저로 열기' : 'Safari로 열기'}
          </button>
        </div>
      )}
      <button type="button" className="text-btn text-13 muted recovery-rotate" disabled={busy} onClick={rotate}>
        코드가 다른 사람에게 알려졌다면 새 코드로 바꾸기
      </button>
    </section>
  )
}

/** 홈 화면 안내: 복구 코드를 아직 챙기지 않은 게스트에게만 보인다. */
export function RecoveryBanner() {
  const { user } = useAuth()
  const [hidden, setHidden] = useState(() => !user.guest || recoverySaved(user.id))
  if (hidden) return null
  return (
    <div className="push-banner">
      <div className="col grow gap-4 min0">
        <span className="text-15 medium">복구 코드를 챙겨 두세요</span>
        <span className="text-13 muted lh">브라우저 기록이 지워지거나 다른 브라우저로 열어도, 복구 코드가 있으면 내 모임으로 다시 들어올 수 있어요.</span>
        <Link to="/me" className="btn primary mini push-banner-btn">복구 코드 보기</Link>
      </div>
      <button className="icon-btn push-banner-close" aria-label="안내 닫기" onClick={() => { markSaved(user.id); setHidden(true) }}>
        <CloseIcon width={18} height={18} />
      </button>
    </div>
  )
}
