import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { api } from '../api.js'
import IconPicker from '../components/IconPicker.jsx'
import ShareSwitch from '../components/ShareSwitch.jsx'
import TopBar from '../components/TopBar.jsx'
import { useToast } from '../components/Toast.jsx'

const blank = { name: '', intro: '', capOn: false, capacity: '30', endOn: false, endDate: '', endTime: '23:59', approval: false, board: false }

export default function CreateGroupPage({ edit = false }) {
  const { id } = useParams()
  const navigate = useNavigate()
  const toast = useToast()
  const [f, setF] = useState(blank)
  const [group, setGroup] = useState(null) // 고치는 모임
  const [shared, setShared] = useState(false)
  const [icon, setIcon] = useState({ icon: '', file: null })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const set = (k) => (e) => { setF({ ...f, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value }); setError('') }

  useEffect(() => {
    if (!edit) return
    api.group(id).then((g) => { setGroup(g); setShared(g.shared); setIcon({ icon: g.icon ?? '', file: null }); setF({
      name: g.name,
      intro: g.intro ?? '',
      capOn: g.capacity != null,
      capacity: String(g.capacity ?? 30),
      endOn: g.autoEndAt != null,
      endDate: g.autoEndAt?.slice(0, 10) ?? '',
      endTime: g.autoEndAt?.slice(11, 16) ?? '23:59',
      approval: g.approvalRequired,
      board: g.board,
    }) }).catch((e) => toast(e.message))
  }, [edit, id, toast])

  const submit = async (e) => {
    e.preventDefault()
    if (!f.name.trim()) return setError('모임 이름을 적어 주세요.')
    const cap = Number(f.capacity)
    if (!f.board && f.capOn && (!Number.isInteger(cap) || cap < 2 || cap > 100)) return setError('정원은 2명부터 100명까지 정할 수 있어요.')
    if (!f.board && f.endOn && !f.endDate) return setError('종료 날짜를 골라 주세요.')
    const body = {
      name: f.name,
      intro: f.intro,
      capacity: f.capOn && !f.board ? cap : null,
      autoEndAt: f.endOn && !f.board ? `${f.endDate}T${f.endTime || '23:59'}` : null,
      approvalRequired: f.approval,
      board: f.board,
      shared: group?.boardName ? shared : null,
    }
    setBusy(true)
    try {
      body.icon = icon.file ? (await api.upload([icon.file])).urls[0] : icon.icon
      if (edit) {
        await api.updateGroup(id, body)
        toast('모임 설정을 저장했어요.')
        navigate(`/g/${id}`, { replace: true })
      } else {
        const g = await api.createGroup(body)
        navigate(`/g/${g.id}?invite=1`, { replace: true })
      }
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <div className="page">
      <TopBar title={edit ? '모임 설정' : '새 모임 만들기'} close />
      <form className="col gap-20 pad-20-16" onSubmit={submit}>
        {!edit && (
          <div className="col gap-8">
            <div className="segmented" role="group" aria-label="방 종류">
              <button type="button" aria-pressed={!f.board} className={f.board ? '' : 'on'} onClick={() => { setF({ ...f, board: false }); setError('') }}>모임</button>
              <button type="button" aria-pressed={f.board} className={f.board ? 'on' : ''} onClick={() => { setF({ ...f, board: true }); setError('') }}>게시판 방</button>
            </div>
            <p className="text-13 muted lh">{f.board ? '종료 없이 계속 쓰는 방이에요. 멤버 누구나 이 안에서 소모임을 열 수 있어요.' : '일정을 정해서 모이고, 끝나면 지난 모임으로 보관해요.'}</p>
          </div>
        )}
        <label className="field">
          <span className="field-label">모임 이름</span>
          <input value={f.name} onChange={set('name')} maxLength={40} placeholder="예: 강남 볼링 소모임" />
        </label>
        <label className="field">
          <span className="field-label">소개 <span className="muted normal">(선택)</span></span>
          <textarea rows={3} value={f.intro} onChange={set('intro')} maxLength={500} placeholder="어떤 모임인지 적어 주세요" />
        </label>
        <IconPicker name={f.name} value={icon} onChange={(v) => { setIcon(v); setError('') }} />
        <fieldset className="settings">
          <legend className="field-label">모임 설정</legend>
          {!f.board && <div className="setting">
            <label className="check"><input type="checkbox" checked={f.capOn} onChange={set('capOn')} />정원 제한</label>
            {f.capOn && (
              <div className="row gap-8 sub-field">
                <input className="narrow" type="number" inputMode="numeric" min={2} max={100} value={f.capacity} onChange={set('capacity')} aria-label="정원" />
                <span className="text-14 muted">명 (최대 100명)</span>
              </div>
            )}
          </div>}
          {!f.board && <div className="setting">
            <label className="check"><input type="checkbox" checked={f.endOn} onChange={set('endOn')} />자동 종료</label>
            {f.endOn && (
              <div className="row gap-8 sub-field">
                <input type="date" value={f.endDate} onChange={set('endDate')} aria-label="종료 날짜" />
                <input type="time" value={f.endTime} onChange={set('endTime')} aria-label="종료 시간" />
              </div>
            )}
          </div>}
          <div className="setting">
            <label className="check"><input type="checkbox" checked={f.approval} onChange={set('approval')} />입장할 때 방장 승인 받기</label>
          </div>
        </fieldset>
        {group?.boardName && <ShareSwitch home={group.boardName} rooms={group.linkedRooms} checked={shared} onChange={setShared} />}
        {error && <p className="error">{error}</p>}
        <button className="btn primary big" disabled={busy}>{edit ? '저장' : '모임 만들고 초대 링크 받기'}</button>
      </form>
    </div>
  )
}
