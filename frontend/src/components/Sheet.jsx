import { useEffect } from 'react'

/** 아래에서 올라오는 시트. */
export default function Sheet({ open, onClose, title, children }) {
  useEffect(() => {
    if (!open) return
    const onKey = (e) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [open, onClose])
  if (!open) return null
  return (
    <div className="sheet-layer">
      <div className="scrim" onClick={onClose} />
      <section className="sheet" role="dialog" aria-modal="true" aria-label={title}>
        <div className="sheet-handle" />
        {title && <h2 className="sheet-title">{title}</h2>}
        {children}
      </section>
    </div>
  )
}

export function SheetAction({ icon, children, danger, ...props }) {
  return (
    <button className={`sheet-action ${danger ? 'danger' : ''}`} {...props}>
      {icon}
      <span>{children}</span>
    </button>
  )
}
