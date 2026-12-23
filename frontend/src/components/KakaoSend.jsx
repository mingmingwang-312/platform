import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { KakaoButton } from '../pages/StartPage.jsx'
import Avatar from './Avatar.jsx'
import { CommentIcon } from './Icons.jsx'
import Sheet from './Sheet.jsx'
import { useToast } from './Toast.jsx'

/** 내가 쓴 공지·글에 붙는 '카톡으로 보내기'. 받을 카톡 친구를 직접 골라 보낸다. 글을 막 올렸으면(?kakao=1) 바로 열린다. */
export default function KakaoSend({ post }) {
  const { user } = useAuth()
  const mine = post.author.user.id === user.id
  const [params, setParams] = useSearchParams()
  const [status, setStatus] = useState(null)
  const [open, setOpen] = useState(false)
  const auto = params.get('kakao') === '1'

  useEffect(() => {
    if (mine) api.kakaoMessage().then(setStatus).catch(() => {})
  }, [mine])
  useEffect(() => {
    if (!auto || !status) return
    if (status.on) setOpen(true)
    setParams((p) => { p.delete('kakao'); return p }, { replace: true })
  }, [auto, status, setParams])

  if (!mine || !status?.available) return null
  return (
    <div className="pad-x">
      <button className="btn ghost full" onClick={() => setOpen(true)}><CommentIcon width={18} height={18} />카톡으로 보내기</button>
      <Sheet open={open} onClose={() => setOpen(false)} title="카톡으로 보내기">
        {user.guest || !status.on || status.expired
          ? <Connect status={status} guest={user.guest} />
          : <Friends postId={post.id} onStatus={setStatus} onDone={() => setOpen(false)} />}
      </Sheet>
    </div>
  )
}

function Connect({ status, guest }) {
  const { startKakaoMessage } = useAuth()
  const toast = useToast()
  const [busy, setBusy] = useState(false)
  const here = window.location.pathname
  const connect = () => {
    setBusy(true)
    startKakaoMessage(`${here}?kakao=1`).catch((e) => { toast(e.message); setBusy(false) })
  }
  return (
    <div className="col gap-12 pad-sheet">
      <p className="text-14 muted lh">
        {guest ? '카카오를 연결하면 카톡 친구에게 이 글을 보낼 수 있어요.'
          : status.expired ? '카카오 연결이 끊겼어요. 다시 연결하면 카톡을 보낼 수 있어요.'
          : '카톡 친구 목록과 메시지 보내기에 동의하면, 받을 친구를 골라 이 글을 보낼 수 있어요.'}
      </p>
      {guest ? <KakaoButton returnTo={here}>카카오 연결하기</KakaoButton>
        : <button className="btn kakao" disabled={busy} onClick={connect}>{status.expired ? '다시 연결하기' : '동의하고 친구 고르기'}</button>}
    </div>
  )
}

function Friends({ postId, onStatus, onDone }) {
  const toast = useToast()
  const [list, setList] = useState(null)
  const [error, setError] = useState('')
  const [picked, setPicked] = useState([])
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    let stopped = false
    api.kakaoFriends(postId).then((l) => !stopped && setList(l)).catch((e) => {
      if (stopped) return
      setError(e.message)
      api.kakaoMessage().then((s) => !stopped && s.expired && onStatus(s)).catch(() => {})
    })
    return () => { stopped = true }
  }, [postId, onStatus])

  const toggle = (id) => setPicked((p) => (p.includes(id) ? p.filter((x) => x !== id) : [...p, id]))
  const all = list?.length > 0 && picked.length === list.length
  const send = async () => {
    setBusy(true)
    setError('')
    try {
      const r = await api.kakaoSend(postId, picked)
      toast(r.error ? `${r.sent}명에게 보냈어요. 나머지는 못 보냈어요. ${r.error}` : `${r.sent}명에게 카톡을 보냈어요.`)
      onDone()
    } catch (e) {
      setError(e.message)
      setBusy(false)
    }
  }

  return (
    <div className="col gap-12 pad-sheet">
      <p className="text-13 muted lh">내 이름으로 된 카톡으로 가요. 카톡 친구 중에 Gruping에서 카카오톡 메시지를 켠 모임 사람만 보여요.</p>
      {!list && !error && <p className="text-14 muted">친구를 불러오는 중…</p>}
      {list?.length === 0 && <p className="text-14 lh">아직 보낼 수 있는 친구가 없어요. 친구가 알림 화면에서 카카오톡 메시지를 켜면 여기에 보여요.</p>}
      {list?.length > 0 && (
        <div className="friend-list">
          {list.length > 1 && (
            <label className="friend-row"><span className="grow text-14 strong">모두 고르기</span>
              <input type="checkbox" checked={all} onChange={() => setPicked(all ? [] : list.map((f) => f.user.id))} /></label>
          )}
          {list.map((f) => (
            <label key={f.user.id} className="friend-row">
              <Avatar user={f.user} size={36} />
              <span className="grow text-15 ellipsis">{f.user.name}</span>
              {f.mentioned && <span className="pill accent">태그함</span>}
              <input type="checkbox" checked={picked.includes(f.user.id)} onChange={() => toggle(f.user.id)} />
            </label>
          ))}
        </div>
      )}
      {error && <p className="error">{error}</p>}
      {list?.length > 0 && (
        <button className="btn kakao" disabled={busy || picked.length === 0} onClick={send}>
          {busy ? '보내는 중' : picked.length ? `${picked.length}명에게 카톡 보내기` : '받을 친구를 골라 주세요'}
        </button>
      )}
    </div>
  )
}
