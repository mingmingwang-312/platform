import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { api } from '../api.js'
import ShareSwitch from '../components/ShareSwitch.jsx'
import TopBar from '../components/TopBar.jsx'
import { dateKey } from '../format.js'

/** 게시판 방에서 소모임 열기. */
export default function NewMeetupPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [board, setBoard] = useState(null)
  const [f, setF] = useState({ name: '', intro: '', date: '', time: '19:00', place: '', capacity: '' })
  const [shared, setShared] = useState(false)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const set = (k) => (e) => { setF({ ...f, [k]: e.target.value }); setError('') }

  useEffect(() => { api.group(id).then(setBoard).catch((e) => setError(e.message)) }, [id])

  const submit = async (e) => {
    e.preventDefault()
    if (!f.name.trim()) return setError('소모임 이름을 적어 주세요.')
    const cap = f.capacity === '' ? null : Number(f.capacity)
    if (cap != null && (!Number.isInteger(cap) || cap < 2 || cap > 100)) return setError('정원은 2명부터 100명까지 정할 수 있어요.')
    if (f.place.trim() && !f.date) return setError('장소를 정하려면 날짜도 골라 주세요.')
    setBusy(true)
    try {
      const g = await api.openMeetup(id, {
        name: f.name, intro: f.intro, eventAt: f.date ? `${f.date}T${f.time || '00:00'}` : null, placeName: f.place, capacity: cap, shared,
      })
      navigate(`/g/${g.id}`, { replace: true })
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <div className="page">
      <TopBar title="소모임 열기" close to={`/g/${id}`} />
      <form className="col gap-20 pad-20-16" onSubmit={submit}>
        <label className="field">
          <span className="field-label">소모임 이름</span>
          <input value={f.name} onChange={set('name')} maxLength={40} placeholder="예: 토요일 볼링" />
        </label>
        <div className="row gap-10">
          <label className="field grow min0"><span className="field-label">날짜 <span className="muted normal">(선택)</span></span><input type="date" min={dateKey(new Date())} value={f.date} onChange={set('date')} /></label>
          <label className="field grow min0"><span className="field-label">시간</span><input type="time" value={f.time} onChange={set('time')} disabled={!f.date} /></label>
        </div>
        <div className="row gap-10">
          <label className="field grow min0"><span className="field-label">장소 <span className="muted normal">(선택)</span></span><input value={f.place} onChange={set('place')} maxLength={100} placeholder="예: 강남역 볼링장" /></label>
          <label className="field meetup-cap"><span className="field-label">정원</span><input type="number" inputMode="numeric" min={2} max={100} value={f.capacity} onChange={set('capacity')} placeholder="없음" /></label>
        </div>
        <label className="field">
          <span className="field-label">소개 <span className="muted normal">(선택)</span></span>
          <textarea rows={2} value={f.intro} onChange={set('intro')} maxLength={500} placeholder="어떤 모임인지 적어 주세요. 참여 전에도 보여요." />
        </label>
        {board && <ShareSwitch home={board.name} rooms={board.linkedRooms} checked={shared} onChange={setShared} />}
        {error && <p className="error">{error}</p>}
        <button className="btn primary big" disabled={busy || !board}>소모임 열기</button>
      </form>
    </div>
  )
}
