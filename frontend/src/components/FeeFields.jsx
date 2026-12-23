import { useRef, useState } from 'react'
import { won } from '../format.js'
import { findPayLink, readQr } from '../qr.js'
import { CloseIcon, PhotoIcon } from './Icons.jsx'

export const emptyFee = { amount: '', bank: '', account: '', holder: '', payLink: '' }

/** 공지 쓰기의 회비 칸. */
export default function FeeFields({ fee, onChange }) {
  const fileRef = useRef()
  const [qrError, setQrError] = useState('')
  const set = (k, v) => onChange({ ...fee, [k]: v })

  // 카카오톡에서 '링크 공유'로 복사하면 주소 앞뒤에 안내 글이 붙을 수 있어서 주소만 골라낸다.
  const setLink = (text) => {
    setQrError('')
    set('payLink', findPayLink(text) ?? text)
  }

  const readImage = async (e) => {
    const file = e.target.files[0]
    e.target.value = ''
    if (!file) return
    setQrError('')
    const link = findPayLink(await readQr(file).catch(() => null))
    if (link) set('payLink', link)
    else setQrError('이미지에서 카카오페이 송금 QR을 찾지 못했어요.')
  }

  return (
    <div className="col gap-10">
      <label className="field">1인 회비
        <input inputMode="numeric" value={fee.amount ? won(fee.amount) : ''} placeholder="예: 25,000원"
          onChange={(e) => {
            // '25,000원'에서 '원'만 지워지면 마지막 숫자를 지운 것으로 본다.
            const digits = e.target.value.replace(/\D/g, '').replace(/^0+/, '').slice(0, 7)
            const erasedUnit = fee.amount && digits === String(fee.amount) && !e.target.value.includes('원')
            set('amount', erasedUnit ? digits.slice(0, -1) : digits)
          }} />
      </label>
      <div className="row gap-8 fee-bank-row">
        <label className="field">은행<input value={fee.bank} onChange={(e) => set('bank', e.target.value)} maxLength={20} placeholder="카카오뱅크" /></label>
        <label className="field grow">계좌번호<input inputMode="tel" value={fee.account} onChange={(e) => set('account', e.target.value)} maxLength={40} /></label>
      </div>
      <label className="field">예금주<input value={fee.holder} onChange={(e) => set('holder', e.target.value)} maxLength={20} /></label>
      <div className="col gap-8">
        <label className="field">
          <span className="field-label">카카오페이 송금 링크 <span className="muted normal">(선택)</span></span>
          <span className="row gap-4">
            <input className="grow" type="url" value={fee.payLink} onChange={(e) => setLink(e.target.value)} placeholder="링크 붙여넣기" />
            {fee.payLink && <button type="button" className="icon-btn muted" aria-label="송금 링크 지우기" onClick={() => setLink('')}><CloseIcon width={18} height={18} /></button>}
          </span>
        </label>
        <button type="button" className="btn dashed" onClick={() => fileRef.current.click()}><PhotoIcon width={18} height={18} />송금 QR 이미지에서 가져오기</button>
        <input ref={fileRef} type="file" accept="image/*" hidden onChange={readImage} />
        {qrError ? <p className="error" role="alert">{qrError}</p> : <p className="text-13 muted">링크를 넣으면 공지에 카카오페이로 보내기 버튼이 보여요.</p>}
      </div>
    </div>
  )
}
