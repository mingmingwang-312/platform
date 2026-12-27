export const DAYS = ['일', '월', '화', '수', '목', '금', '토']

// 서버는 한국 시간 LocalDateTime("2026-12-21T19:00:00")을 준다.
export const parseLocal = (s) => (s ? new Date(s.length === 16 ? `${s}:00` : s) : null)

export function timeText(d) {
  const h = d.getHours()
  const m = d.getMinutes()
  const ampm = h < 12 ? '오전' : '오후'
  const hh = h % 12 === 0 ? 12 : h % 12
  return `${ampm} ${hh}:${String(m).padStart(2, '0')}`
}

/** 12월 21일 (토) 오후 7:00 */
export function eventText(s) {
  const d = parseLocal(s)
  if (!d) return ''
  return `${d.getMonth() + 1}월 ${d.getDate()}일 (${DAYS[d.getDay()]}) ${timeText(d)}`
}

/** 12/21 (토) */
export function shortDate(s) {
  const d = parseLocal(s)
  if (!d) return ''
  return `${d.getMonth() + 1}/${d.getDate()} (${DAYS[d.getDay()]})`
}

/** 12/21 (토) 7시 */
export function shortEvent(s) {
  const d = parseLocal(s)
  if (!d) return ''
  const h = d.getHours() % 12 === 0 ? 12 : d.getHours() % 12
  const m = d.getMinutes() ? ` ${d.getMinutes()}분` : ''
  return `${shortDate(s)} ${h}시${m}`
}

/** 12/21 (토) 오후 7:00 */
export function shortDateTime(s) {
  const d = parseLocal(s)
  return d ? `${shortDate(s)} ${timeText(d)}` : ''
}

export function dayText(s) {
  const d = parseLocal(s)
  if (!d) return ''
  return `${d.getMonth() + 1}월 ${d.getDate()}일`
}

export function timeAgo(iso) {
  const diff = (Date.now() - new Date(iso).getTime()) / 1000
  if (diff < 60) return '방금'
  if (diff < 3600) return `${Math.floor(diff / 60)}분 전`
  if (diff < 86400) return `${Math.floor(diff / 3600)}시간 전`
  if (diff < 86400 * 7) return `${Math.floor(diff / 86400)}일 전`
  const d = new Date(iso)
  return `${d.getMonth() + 1}월 ${d.getDate()}일`
}

/** 25000 → 25,000원 */
export const won = (n) => `${Number(n).toLocaleString('ko-KR')}원`

/** Date → 2026-12-21 */
export const dateKey = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`

export const roleLabel = (role) => ({ OWNER: '방장', MANAGER: '부방장' })[role] ?? ''

export const mapSearchUrl = (place) =>
  `https://map.kakao.com/link/search/${encodeURIComponent(place.address || place.name)}`

export const inviteUrl = (code) => `${window.location.origin}/join/${code}`

/** <input type="datetime-local"> 값 → 서버 형식 */
export const toLocalValue = (date, time) => (date ? `${date}T${time || '00:00'}` : null)

/** Instant(ISO, UTC) → 12/18 */
export function monthDay(iso) {
  const d = new Date(iso)
  return `${d.getMonth() + 1}/${d.getDate()}`
}
