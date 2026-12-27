/** 연결된 방에도 올리기. 연결된 방이 없으면 보이지 않는다. */
export default function ShareSwitch({ home, rooms, checked, onChange }) {
  if (!rooms?.length) return null
  return (
    <div className="col gap-8">
      <div className="toggle-list">
        <label className="toggle-row">
          <span className="col min0">
            <span className="text-15 strong">연결된 방에도 올리기</span>
            <span className="text-13 muted">연결된 방: {rooms.join(', ')}</span>
          </span>
          <input type="checkbox" className="switch" checked={checked} onChange={(e) => onChange(e.target.checked)} />
        </label>
      </div>
      <p className="text-13 strong green" aria-live="polite">{checked ? `${[home, ...rooms].join(', ')} 게시판에 올라가요.` : `${home} 게시판에만 올라가요.`}</p>
    </div>
  )
}
