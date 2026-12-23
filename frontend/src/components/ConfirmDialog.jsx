import { useEffect, useRef } from 'react'

/** 가운데 뜨는 확인 창. 취소하거나 바깥을 누르면 아무것도 바뀌지 않는다. */
export default function ConfirmDialog({ title, children, okLabel = '확인', onOk, onCancel }) {
  const boxRef = useRef(null)
  const cancelRef = useRef(onCancel)
  useEffect(() => { cancelRef.current = onCancel })

  useEffect(() => {
    const opener = document.activeElement
    const buttons = boxRef.current.querySelectorAll('button')
    buttons[0].focus({ preventScroll: true })
    const onKey = (e) => {
      if (e.key === 'Escape') cancelRef.current()
      if (e.key !== 'Tab') return
      // 창이 떠 있는 동안 포커스가 뒤 화면으로 빠지지 않게 한다.
      e.preventDefault()
      buttons[document.activeElement === buttons[0] ? 1 : 0].focus()
    }
    window.addEventListener('keydown', onKey)
    return () => {
      window.removeEventListener('keydown', onKey)
      opener?.focus?.({ preventScroll: true })
    }
  }, [])

  return (
    <div className="peek-layer">
      <div className="scrim" onClick={onCancel} />
      <section ref={boxRef} className="peek" role="alertdialog" aria-modal="true" aria-label={title}>
        <h2 className="peek-name">{title}</h2>
        <div className="peek-bio">{children}</div>
        <div className="row gap-8 full peek-edit">
          <button type="button" className="btn grow" onClick={onCancel}>취소</button>
          <button type="button" className="btn primary grow" onClick={onOk}>{okLabel}</button>
        </div>
      </section>
    </div>
  )
}
