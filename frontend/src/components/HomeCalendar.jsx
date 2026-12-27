import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api.js'
import { DAYS, dateKey, parseLocal, timeText } from '../format.js'
import { ChevronIcon } from './Icons.jsx'

const COLORS = ['#A45F46', '#4FA9AD', '#8F7E64', '#5B7FB5', '#D09A34', '#8A5A83']
const STATUS = { GOING: '참석', NOT_GOING: '못 가요' }

/** 내 모임들의 일정을 한 달씩 보여 준다. 날짜를 누르면 그날 일정이 아래에 나온다. */
export default function HomeCalendar({ groups }) {
  const [today] = useState(() => new Date())
  const [month, setMonth] = useState(() => new Date(today.getFullYear(), today.getMonth(), 1))
  const [selected, setSelected] = useState(() => dateKey(today))
  const [events, setEvents] = useState([])
  const [error, setError] = useState('')

  const year = month.getFullYear()
  const m = month.getMonth()
  useEffect(() => {
    let current = true
    setEvents([])
    setError('')
    api.calendar(dateKey(new Date(year, m, 1)), dateKey(new Date(year, m + 1, 1)))
      .then((list) => current && setEvents(list))
      .catch((e) => current && setError(e.message))
    return () => { current = false }
  }, [year, m])

  const byDay = useMemo(() => Map.groupBy ? Map.groupBy(events, (e) => e.eventAt.slice(0, 10)) : events.reduce((map, e) => {
    const k = e.eventAt.slice(0, 10)
    return map.set(k, [...(map.get(k) ?? []), e])
  }, new Map()), [events])
  // 모임마다 늘 같은 색이 되도록 만들어진 순서로 색을 정한다.
  const colorOf = useMemo(() => {
    const ids = groups.map((g) => g.id).sort((a, b) => a - b)
    return (id) => COLORS[Math.max(0, ids.indexOf(id)) % COLORS.length]
  }, [groups])

  const move = (step) => {
    const next = new Date(year, m + step, 1)
    setMonth(next)
    setSelected(dateKey(next.getFullYear() === today.getFullYear() && next.getMonth() === today.getMonth() ? today : next))
  }

  const blanks = month.getDay()
  const count = new Date(year, m + 1, 0).getDate()
  const picked = parseLocal(`${selected}T00:00`)
  const dayEvents = byDay.get(selected) ?? []
  return (
    <>
      <section className="calendar" aria-label={`${year}년 ${m + 1}월 일정`}>
        <div className="row">
          <button type="button" className="icon-btn" aria-label="이전 달" onClick={() => move(-1)}><ChevronIcon dir="left" width={20} height={20} /></button>
          <h2 className="text-17 strong grow center" aria-live="polite">{year}년 {m + 1}월</h2>
          <button type="button" className="icon-btn" aria-label="다음 달" onClick={() => move(1)}><ChevronIcon width={20} height={20} /></button>
        </div>
        <div className="calendar-grid">
          {DAYS.map((d, i) => <span key={d} className={`calendar-head ${i === 0 ? 'sun' : ''}`}>{d}</span>)}
          {Array.from({ length: count }, (_, i) => {
            const key = dateKey(new Date(year, m, i + 1))
            const list = byDay.get(key) ?? []
            return (
              <button key={key} type="button" style={i === 0 ? { gridColumnStart: blanks + 1 } : undefined}
                className={`calendar-day ${(blanks + i) % 7 === 0 ? 'sun' : ''} ${key === selected ? 'on' : ''} ${key === dateKey(today) ? 'today' : ''}`}
                aria-pressed={key === selected} aria-label={`${m + 1}월 ${i + 1}일${list.length ? `, 일정 ${list.length}개` : ''}`}
                onClick={() => setSelected(key)}>
                <span className="calendar-num">{i + 1}</span>
                <span className="calendar-dots">{list.slice(0, 3).map((e) => <span key={e.postId} style={{ background: colorOf(e.groupId) }} />)}</span>
              </button>
            )
          })}
        </div>
      </section>
      <section className="col gap-10">
        <h2 className="h2">{picked.getMonth() + 1}월 {picked.getDate()}일 {DAYS[picked.getDay()]}요일</h2>
        {error && <p className="error">{error}</p>}
        {!error && dayEvents.length === 0 && <div className="empty-card">이날은 일정이 없어요.</div>}
        {dayEvents.map((e) => (
          <Link key={e.postId} to={e.type === 'NOTICE' ? `/g/${e.groupId}/notice/${e.postId}` : `/p/${e.postId}`} className="calendar-event">
            <span className="calendar-bar" style={{ background: colorOf(e.groupId) }} />
            <span className="col gap-2 grow min0">
              <span className="text-15 strong ellipsis">{e.title}</span>
              <span className="text-13 muted">{[timeText(parseLocal(e.eventAt)), e.placeName].filter(Boolean).join(' · ')}</span>
              <span className="text-13 muted ellipsis">{e.groupName}{e.attendanceEnabled ? ` · 참석 ${e.going}명` : ''}</span>
            </span>
            {e.attendanceEnabled && <span className={`pill ${e.myStatus === 'GOING' ? 'green' : ''}`}>{STATUS[e.myStatus] ?? '미정'}</span>}
          </Link>
        ))}
      </section>
    </>
  )
}
