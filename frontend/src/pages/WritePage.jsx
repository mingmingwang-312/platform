import { useEffect, useRef, useState } from 'react'
import { useNavigate, useParams, useSearchParams } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import Avatar from '../components/Avatar.jsx'
import FeeFields, { emptyFee } from '../components/FeeFields.jsx'
import { CloseIcon, PhotoIcon, PinIcon, PollIcon } from '../components/Icons.jsx'
import MentionTextarea, { findTags } from '../components/MentionTextarea.jsx'
import Sheet from '../components/Sheet.jsx'
import { useToast } from '../components/Toast.jsx'
import { shortDate } from '../format.js'

const TYPES = [
  { key: 'POST', label: '게시글' },
  { key: 'NOTICE', label: '공지' },
]
const MAX_PHOTOS = 10
const placeLabel = (i) => `${i + 1}차`

export default function WritePage() {
  const { id } = useParams()
  const gid = Number(id)
  const [params] = useSearchParams()
  const editId = params.get('edit')
  const navigate = useNavigate()
  const toast = useToast()
  const { user } = useAuth()
  const fileRef = useRef()
  const bodyRef = useRef()

  const [group, setGroup] = useState(null)
  const [members, setMembers] = useState([])
  const [type, setType] = useState(params.get('type') === 'NOTICE' ? 'NOTICE' : 'POST')
  const [title, setTitle] = useState('')
  const [body, setBody] = useState('')
  const [photos, setPhotos] = useState([]) // { file, url }
  const [place, setPlace] = useState(null) // 게시글 위치
  const [placeSheet, setPlaceSheet] = useState(false)
  const [placeDraft, setPlaceDraft] = useState({ name: '', address: '' })
  // 일정 (공지는 처음부터 켜 두고, 게시글은 쓰는 사람이 켠다)
  const [eventOn, setEventOn] = useState(null)
  const withEvent = eventOn ?? type === 'NOTICE'
  const [date, setDate] = useState('')
  const [time, setTime] = useState('19:00')
  const [places, setPlaces] = useState([])
  const [attendance, setAttendance] = useState(true)
  const [companions, setCompanions] = useState(false)
  const [withFee, setWithFee] = useState(false)
  const [fee, setFee] = useState(emptyFee)
  // 공지
  const [archivePrevious, setArchivePrevious] = useState(true)
  const [pinned, setPinned] = useState(true)
  const [notifyAll, setNotifyAll] = useState(true)
  const [withPoll, setWithPoll] = useState(params.get('type') === 'POLL')
  // 투표
  const [options, setOptions] = useState(['', ''])
  const [deadline, setDeadline] = useState('')
  const [kakaoOn, setKakaoOn] = useState(false) // 켜 뒀으면 글을 올린 뒤 카톡 보낼 친구를 고르게 한다
  const [keepsEmptyBody, setKeepsEmptyBody] = useState(false) // 수정할 글에 사진이나 투표가 있으면 내용이 없어도 된다
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    api.group(gid).then(setGroup).catch((e) => setError(e.message))
    api.kakaoMessage().then((s) => setKakaoOn(s.available && s.on)).catch(() => {})
    api.members(gid).then((d) => setMembers(d.members)).catch(() => {})
  }, [gid])

  useEffect(() => {
    if (!editId) return
    api.post(editId).then((p) => {
      setType(p.type)
      setTitle(p.title ?? '')
      setBody(p.body)
      setEventOn(!!p.eventAt)
      if (p.eventAt) {
        setDate(p.eventAt.slice(0, 10))
        setTime(p.eventAt.slice(11, 16))
      }
      if (p.type === 'POST' && !p.eventAt) setPlace(p.places[0] ?? null)
      else setPlaces(p.places)
      setKeepsEmptyBody(p.images.length > 0 || !!p.poll)
      setAttendance(!p.eventAt || !!p.attendance)
      setPinned(p.pinned)
      setCompanions(!!p.attendance?.companionsAllowed)
      if (p.fee) {
        setWithFee(true)
        setFee({ amount: String(p.fee.amount), bank: p.fee.bank ?? '', account: p.fee.account ?? '', holder: p.fee.holder ?? '', payLink: p.fee.payLink ?? '' })
      }
    }).catch((e) => setError(e.message))
  }, [editId])

  useEffect(() => () => photos.forEach((p) => URL.revokeObjectURL(p.url)), []) // eslint-disable-line react-hooks/exhaustive-deps

  const manager = group?.myRole === 'OWNER' || group?.myRole === 'MANAGER'
  const prevSchedule = group?.next

  const addPhotos = (e) => {
    const files = [...e.target.files].slice(0, MAX_PHOTOS - photos.length)
    setPhotos((p) => [...p, ...files.map((file) => ({ file, url: URL.createObjectURL(file) }))])
    e.target.value = ''
  }
  const removePhoto = (i) => setPhotos((p) => { URL.revokeObjectURL(p[i].url); return p.filter((_, j) => j !== i) })

  const insertAt = () => {
    const el = bodyRef.current
    const pos = el?.selectionStart ?? body.length
    const sep = pos > 0 && !/\s/.test(body[pos - 1]) ? ' @' : '@'
    const next = body.slice(0, pos) + sep + body.slice(pos)
    setBody(next)
    requestAnimationFrame(() => { el.focus(); el.setSelectionRange(pos + sep.length, pos + sep.length) })
  }

  // 게시글에 붙인 위치는 일정을 켜면 일정 장소로, 끄면 다시 글의 위치로 옮긴다.
  const toggleEvent = (on) => {
    setEventOn(on)
    if (type !== 'POST') return
    if (on && place) {
      setPlaces([place])
      setPlace(null)
    } else if (!on && places[0]?.name?.trim()) {
      setPlace(places[0])
    }
  }

  const setPlaceField = (i, k, v) => setPlaces((list) => list.map((p, j) => (j === i ? { ...p, [k]: v } : p)))

  const submit = async () => {
    setError('')
    const pollOptions = options.map((o) => o.trim()).filter(Boolean)
    const poll = withPoll && !editId
    if (type === 'POST' && !body.trim() && photos.length === 0 && !poll && !keepsEmptyBody) return setError('내용이나 사진을 넣어 주세요.')
    if (type === 'NOTICE' && !title.trim()) return setError('공지 제목을 적어 주세요.')
    if (withEvent && !date) return setError('일정 날짜를 골라 주세요.')
    const checks = withEvent && attendance
    const feeBody = checks && withFee ? { ...fee, amount: Number(fee.amount) } : null
    if (feeBody && !feeBody.amount) return setError('1인 회비를 적어 주세요.')
    if (feeBody && !fee.account.trim() && !fee.payLink.trim()) return setError('회비를 받을 계좌번호를 적어 주세요.')
    if (poll && pollOptions.length < 2) return setError('투표 선택지를 두 개 이상 적어 주세요.')
    setBusy(true)
    try {
      const eventAt = withEvent ? `${date}T${time || '00:00'}` : null
      const cleanPlaces = places.filter((p) => p.name?.trim()).map((p, i) => ({ ...p, label: places.length > 1 || p.label ? (p.label || placeLabel(i)) : null }))
      const postPlaces = type === 'NOTICE' || withEvent ? cleanPlaces : place ? [place] : []
      if (editId) {
        await api.updatePost(editId, {
          ...(type === 'NOTICE' && { title, pinned, notifyAll }),
          body, eventAt, clearEvent: !eventAt, places: postPlaces, attendanceEnabled: checks,
          companionsAllowed: checks && companions, fee: feeBody, clearFee: !feeBody,
        })
        navigate(type === 'NOTICE' ? `/g/${gid}/notice/${editId}` : `/p/${editId}`, { replace: true })
        return
      }
      const imageUrls = photos.length ? (await api.upload(photos.map((p) => p.file))).urls : []
      const created = await api.createPost(gid, {
        type,
        title: type === 'POST' && !poll ? null : title,
        body,
        imageUrls,
        eventAt,
        places: postPlaces,
        attendanceEnabled: checks,
        companionsAllowed: checks && companions,
        fee: feeBody,
        archivePrevious,
        pinned,
        notifyAll,
        pollOptions: poll ? pollOptions : [],
        pollDeadline: deadline ? `${deadline}T23:59` : null,
      })
      const tagged = findTags(body, members, user.id).some((t) => t.tag)
      if (type === 'NOTICE') navigate(`/g/${gid}/notice/${created.id}${kakaoOn ? '?kakao=1' : ''}`, { replace: true })
      else navigate(kakaoOn && tagged ? `/p/${created.id}?kakao=1` : `/g/${gid}`, { replace: true })
    } catch (e) {
      setError(e.message)
      setBusy(false)
    }
  }

  const heading = editId ? (type === 'NOTICE' ? '공지 수정' : '게시글 수정') : type === 'NOTICE' ? '공지 쓰기' : '게시글 쓰기'
  const submitLabel = editId ? '저장' : type === 'POST' ? '올리기' : '등록'

  const photoSection = photos.length > 0 && (
    <div className="col gap-8">
      <span className="text-13 muted">사진 {photos.length} / {MAX_PHOTOS}</span>
      <div className="photo-row">
        {photos.map((p, i) => (
          <div key={p.url} className="photo-thumb" style={{ backgroundImage: `url(${p.url})` }}>
            <button type="button" aria-label={`사진 ${i + 1} 빼기`} onClick={() => removePhoto(i)}><CloseIcon width={14} height={14} /></button>
          </div>
        ))}
        {photos.length < MAX_PHOTOS && (
          <button type="button" className="photo-add" aria-label="사진 추가" onClick={() => fileRef.current.click()}><PhotoIcon />추가</button>
        )}
      </div>
    </div>
  )

  const pollFields = (
    <div className="col gap-8">
      {options.map((o, i) => (
        <div key={i} className="row gap-8">
          <input className="grow" value={o} maxLength={100} placeholder={`선택지 ${i + 1}`} aria-label={`선택지 ${i + 1}`}
            onChange={(e) => setOptions(options.map((x, j) => (j === i ? e.target.value : x)))} />
          {options.length > 2 && (
            <button type="button" className="icon-btn muted" aria-label={`선택지 ${i + 1} 빼기`} onClick={() => setOptions(options.filter((_, j) => j !== i))}>
              <CloseIcon width={18} height={18} />
            </button>
          )}
        </div>
      ))}
      {options.length < 10 && <button type="button" className="text-btn green strong left" onClick={() => setOptions([...options, ''])}>+ 선택지 추가</button>}
      <label className="field">
        <span className="field-label">마감일 <span className="muted normal">(선택)</span></span>
        <input type="date" value={deadline} onChange={(e) => setDeadline(e.target.value)} />
      </label>
    </div>
  )

  const eventFields = (
    <fieldset className="settings">
      <legend className="field-label">
        <label className="check"><input type="checkbox" checked={withEvent} onChange={(e) => toggleEvent(e.target.checked)} />모임 일정 붙이기</label>
      </legend>
      {withEvent && (
        <>
          <div className="row gap-8">
            <label className="field grow">날짜<input type="date" value={date} onChange={(e) => setDate(e.target.value)} /></label>
            <label className="field grow">시간<input type="time" value={time} onChange={(e) => setTime(e.target.value)} /></label>
          </div>
          <div className="col gap-8">
            <span className="text-14 medium">장소</span>
            {places.length === 0 && <span className="text-14 muted">아직 미정</span>}
            {places.map((p, i) => (
              <div key={i} className="place-edit">
                <div className="row between">
                  <span className="text-13 strong green">{places.length > 1 ? placeLabel(i) : '장소'}</span>
                  <button type="button" className="text-btn muted text-13" onClick={() => setPlaces(places.filter((_, j) => j !== i))}>빼기</button>
                </div>
                <input value={p.name} onChange={(e) => setPlaceField(i, 'name', e.target.value)} placeholder="장소 이름 (예: 강남 볼링장)" aria-label="장소 이름" maxLength={100} />
                <input value={p.address ?? ''} onChange={(e) => setPlaceField(i, 'address', e.target.value)} placeholder="주소 (선택)" aria-label="주소" maxLength={200} />
                <input value={p.time ?? ''} onChange={(e) => setPlaceField(i, 'time', e.target.value)} placeholder={i === 0 ? '끝나는 시간 (선택, 예: 오후 10:00)' : '시작 시간 (선택, 예: 오후 10:00)'} aria-label="시간" maxLength={50} />
              </div>
            ))}
            {places.length < 5 && (
              <button type="button" className="btn ghost dashed" onClick={() => setPlaces([...places, { name: '', address: '', time: '' }])}>
                + {places.length === 0 ? '장소 추가' : '장소 하나 더 (2차 등)'}
              </button>
            )}
          </div>
          <label className="check">
            <input type="checkbox" checked={attendance} onChange={(e) => setAttendance(e.target.checked)} />
            참석 체크 받기
          </label>
          {attendance && (
            <>
              <label className="check"><input type="checkbox" checked={companions} onChange={(e) => setCompanions(e.target.checked)} />동반인 데려올 수 있어요</label>
              <label className="check"><input type="checkbox" checked={withFee} onChange={(e) => setWithFee(e.target.checked)} />회비 받기</label>
              {withFee && <FeeFields fee={fee} onChange={setFee} />}
            </>
          )}
        </>
      )}
    </fieldset>
  )

  return (
    <div className="page">
      <header className="topbar">
        <button className="icon-btn" aria-label="닫기" onClick={() => navigate(-1)}><CloseIcon /></button>
        <h1 className="topbar-title">{heading}</h1>
        <button className="text-btn green strong pad-r" onClick={submit} disabled={busy}>{busy ? '올리는 중' : submitLabel}</button>
      </header>

      <main className="col gap-16 pad-16">
        {manager && !editId && (
          <div className="segmented" role="tablist" aria-label="글 종류">
            {TYPES.map((t) => (
              <button key={t.key} type="button" role="tab" aria-selected={type === t.key} className={type === t.key ? 'on' : ''} onClick={() => setType(t.key)}>
                {t.label}
              </button>
            ))}
          </div>
        )}

        {type === 'POST' && (
          <>
            <div className="row gap-10">
              <Avatar user={{ ...user, name: group?.myNickname ?? user.name }} size={40} />
              <div className="col">
                <span className="strong text-15">{group?.myNickname ?? user.name}</span>
                <span className="text-13 muted">{group?.name}</span>
              </div>
            </div>
            <label className="sr-only" htmlFor="post-body">글 내용</label>
            <MentionTextarea id="post-body" textareaRef={bodyRef} rows={5} value={body} onChange={setBody} members={members} meId={user.id}
              placeholder="모임 사람들과 나누고 싶은 이야기를 적어 주세요. @로 멤버를 태그할 수 있어요." className="plain-textarea" maxLength={4000} />
            {!editId && photoSection}
            {place && !withEvent && (
              <span className="place-chip text-14">
                <PinIcon width={16} height={16} />{place.name}
                <button type="button" className="icon-btn small" aria-label="위치 빼기" onClick={() => setPlace(null)}><CloseIcon width={14} height={14} /></button>
              </span>
            )}
            <div className="write-tools">
              {!editId && <button type="button" className="icon-btn" aria-label="사진 첨부" onClick={() => fileRef.current.click()} disabled={photos.length >= MAX_PHOTOS}><PhotoIcon /></button>}
              <button type="button" className="icon-btn strong text-18" aria-label="멤버 태그" onClick={insertAt}>@</button>
              {!withEvent && <button type="button" className="icon-btn" aria-label="위치 첨부" onClick={() => setPlaceSheet(true)}><PinIcon /></button>}
              {!editId && <button type="button" className={`icon-btn ${withPoll ? 'green' : ''}`} aria-label={withPoll ? '투표 빼기' : '투표 추가'} aria-pressed={withPoll} onClick={() => setWithPoll(!withPoll)}><PollIcon /></button>}
            </div>
            {withPoll && (
              <fieldset className="settings col gap-8">
                <div className="row between">
                  <span className="field-label">투표</span>
                  <button type="button" className="text-btn muted text-13" onClick={() => setWithPoll(false)}>빼기</button>
                </div>
                <input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={100} placeholder="질문 (선택, 예: 2차 어디로 갈까요?)" aria-label="투표 질문" />
                {pollFields}
              </fieldset>
            )}
            {eventFields}
          </>
        )}
        <input ref={fileRef} type="file" accept="image/jpeg,image/png,image/gif,image/webp" multiple hidden onChange={addPhotos} />

        {type === 'NOTICE' && (
          <>
            <label className="field">
              <span className="field-label">제목</span>
              <input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={100} placeholder="예: 1월 신년 볼링 일정 안내" />
            </label>
            <label className="field">
              <span className="field-label">내용</span>
              <MentionTextarea rows={3} value={body} onChange={setBody} members={members} meId={user.id} maxLength={4000} placeholder="회비, 준비물 같은 안내를 적어 주세요" />
            </label>
            {!editId && (
              <>
                {photoSection}
                {photos.length === 0 && (
                  <button type="button" className="btn ghost dashed" onClick={() => fileRef.current.click()}><PhotoIcon width={18} height={18} />사진 붙이기</button>
                )}
              </>
            )}
            {eventFields}
            <div className="toggle-list">
              {!editId && withEvent && prevSchedule && (
                <label className="toggle-row">
                  <span className="col">
                    <span className="text-15">이전 일정 공지 내리기</span>
                    <span className="text-12 muted">'{prevSchedule.title}{prevSchedule.eventAt ? ` (${shortDate(prevSchedule.eventAt).split(' ')[0]})` : ''}'은 지난 일정으로 보관</span>
                  </span>
                  <input type="checkbox" className="switch" checked={archivePrevious} onChange={(e) => setArchivePrevious(e.target.checked)} />
                </label>
              )}
              <label className="toggle-row"><span className="text-15">맨 위에 고정</span><input type="checkbox" className="switch" checked={pinned} onChange={(e) => setPinned(e.target.checked)} /></label>
              <label className="toggle-row"><span className="text-15">{editId ? '바뀐 내용 멤버 모두에게 알림' : '멤버 모두에게 알림'}</span><input type="checkbox" className="switch" checked={notifyAll} onChange={(e) => setNotifyAll(e.target.checked)} /></label>
              {!editId && <label className="toggle-row"><span className="text-15">투표 같이 올리기</span><input type="checkbox" className="switch" checked={withPoll} onChange={(e) => setWithPoll(e.target.checked)} /></label>}
            </div>
            {withPoll && !editId && pollFields}
          </>
        )}

        {error && <p className="error">{error}</p>}
      </main>

      <Sheet open={placeSheet} onClose={() => setPlaceSheet(false)} title="위치 붙이기">
        <form className="col gap-12 pad-sheet" onSubmit={(e) => {
          e.preventDefault()
          if (!placeDraft.name.trim()) return
          setPlace({ name: placeDraft.name.trim(), address: placeDraft.address.trim() || null })
          setPlaceDraft({ name: '', address: '' })
          setPlaceSheet(false)
        }}>
          <label className="field">장소 이름<input value={placeDraft.name} onChange={(e) => setPlaceDraft({ ...placeDraft, name: e.target.value })} maxLength={100} /></label>
          <label className="field">주소 <input value={placeDraft.address} onChange={(e) => setPlaceDraft({ ...placeDraft, address: e.target.value })} placeholder="선택" maxLength={200} /></label>
          <button className="btn primary">붙이기</button>
        </form>
      </Sheet>
    </div>
  )
}
