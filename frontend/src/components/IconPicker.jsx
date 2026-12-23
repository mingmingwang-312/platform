import { useRef } from 'react'
import GroupBadge from './GroupBadge.jsx'
import { PhotoIcon } from './Icons.jsx'

const EMOJIS = ['🎳', '⚽', '🏀', '🏸', '🎾', '🏃', '🚴', '🥾', '🏕️', '🏊', '🎮', '🎲', '🎬', '🎵', '📷', '📚', '💻', '🎨', '🍽️', '🍻', '☕', '✈️', '🐶', '🌱']

/** 모임 아이콘 고르기. value: { icon, file }. file이 있으면 저장할 때 올릴 새 사진이다. */
export default function IconPicker({ name, value, onChange }) {
  const fileRef = useRef()
  const pickPhoto = (e) => {
    const file = e.target.files[0]
    e.target.value = ''
    if (file) onChange({ icon: URL.createObjectURL(file), file })
  }
  return (
    <fieldset className="settings">
      <legend className="field-label">모임 아이콘 <span className="muted normal">(선택)</span></legend>
      <div className="row gap-12">
        <GroupBadge group={{ name: name.trim() || '모', icon: value.icon }} size={52} />
        <button type="button" className="btn ghost mini" onClick={() => fileRef.current.click()}><PhotoIcon width={16} height={16} />사진 고르기</button>
        {value.icon && <button type="button" className="text-btn muted text-13" onClick={() => onChange({ icon: '', file: null })}>기본으로</button>}
      </div>
      <div className="icon-grid" role="group" aria-label="아이콘 고르기">
        {EMOJIS.map((e) => (
          <button key={e} type="button" className={`icon-choice ${value.icon === e ? 'on' : ''}`} aria-pressed={value.icon === e} onClick={() => onChange({ icon: e, file: null })}>{e}</button>
        ))}
      </div>
      <input ref={fileRef} type="file" accept="image/jpeg,image/png,image/webp" hidden onChange={pickPhoto} />
    </fieldset>
  )
}
