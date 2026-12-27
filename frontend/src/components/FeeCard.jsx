import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api.js'
import { won } from '../format.js'
import ConfirmDialog from './ConfirmDialog.jsx'
import { CheckIcon, CopyIcon } from './Icons.jsx'
import { copyText, useToast } from './Toast.jsx'

const STATUS = {
  WAITING: { label: '송금 전', className: '' },
  SENT: { label: '입금 확인 중', className: 'accent' },
  CONFIRMED: { label: '입금 확인됨', className: 'green' },
}

/** 일정의 회비: 계좌 복사 → 카카오페이로 보내기(링크가 있을 때) → 송금 완료. */
export default function FeeCard({ post, setPost }) {
  const toast = useToast()
  const [asking, setAsking] = useState(false)
  const [busy, setBusy] = useState(false)
  const leftForPay = useRef(false)
  const { fee } = post
  const mine = fee.mine
  const status = mine?.status

  // 송금하러 나갔다가 돌아오면 서버에 저장된 상태를 다시 보여 준다.
  useEffect(() => {
    const onBack = () => {
      if (document.visibilityState !== 'visible' || !leftForPay.current) return
      leftForPay.current = false
      api.post(post.id).then(setPost).catch(() => {})
    }
    document.addEventListener('visibilitychange', onBack)
    return () => document.removeEventListener('visibilitychange', onBack)
  }, [post.id, setPost])

  const setSent = async (sent, message) => {
    setAsking(false)
    setBusy(true)
    try {
      setPost(await api.feeSent(post.id, sent))
      if (message) toast(message)
    } catch (e) {
      toast(e.message)
    } finally {
      setBusy(false)
    }
  }

  // 카카오페이는 송금했는지 알려 주지 않으므로, 누르면 송금 완료로 바꿔 두고 취소할 수 있게 한다.
  const openKakaoPay = () => {
    leftForPay.current = true
    if (status === 'WAITING') setSent(true)
  }

  const copyAccount = async () => {
    if (!(await copyText([fee.bank, fee.account].filter(Boolean).join(' ')))) return
    toast(status === 'WAITING' ? '계좌를 복사했어요. 송금한 뒤 송금 완료를 눌러 주세요.' : '계좌를 복사했어요.')
  }

  return (
    <section className="attend-card" aria-label="회비">
      <div className="row between gap-8">
        <h3 className="text-17 strong">회비</h3>
        {status && <span className={`pill ${STATUS[status].className}`}>{STATUS[status].label}</span>}
      </div>
      <div className="col gap-2">
        <span className="fee-amount">{won(mine ? mine.amount : fee.amount)}</span>
        <span className="text-14 muted">
          {!mine ? '1인 회비' : mine.people > 1 ? `1인 ${won(fee.amount)} × ${mine.people}명` : '1인 회비'}
        </span>
      </div>
      {status !== 'CONFIRMED' && fee.account && (
        <div className="fee-account">
          <div className="col grow min0">
            <span className="text-13 muted">{[fee.bank, fee.holder].filter(Boolean).join(' · ') || '계좌번호'}</span>
            <span className="text-15 strong fee-number">{fee.account}</span>
          </div>
          <button type="button" className="btn small-btn fee-copy" onClick={copyAccount}><CopyIcon width={16} height={16} />복사</button>
        </div>
      )}
      {status === 'WAITING' && (
        <>
          {fee.payLink && (
            <a className="btn kakao full fee-main" href={fee.payLink} target="_blank" rel="noreferrer" onClick={openKakaoPay}>카카오페이로 보내기</a>
          )}
          {fee.account && <p className="text-13 muted center">계좌로 보냈다면 송금한 뒤 송금 완료를 눌러 주세요.</p>}
          <button type="button" className="btn primary full fee-main" onClick={() => setAsking(true)} disabled={busy}>
            <CheckIcon width={18} height={18} />송금 완료
          </button>
        </>
      )}
      {status === 'SENT' && (
        <>
          <p className="text-14 lh">송금 완료로 표시했어요. {post.type === 'NOTICE' ? '방장이' : '글쓴이가'} 입금을 확인하면 끝나요. 아직 보내지 않았다면 취소해 주세요.</p>
          <button type="button" className="btn ghost full" onClick={() => setSent(false, '송금 완료를 취소했어요.')} disabled={busy}>송금 완료 취소</button>
        </>
      )}
      {!mine && <p className="text-14 muted">참석해요를 누르면 송금 완료를 표시할 수 있어요.</p>}
      {post.attendance.canManage && <Link to={`/p/${post.id}/attendance`} className="text-14 link fee-manage">입금 확인하기</Link>}
      {asking && (
        <ConfirmDialog title="정말 송금을 완료했나요?" okLabel="확인" onOk={() => setSent(true, '송금 완료로 표시했어요.')} onCancel={() => setAsking(false)}>
          {won(mine.amount)}을 보냈다면 확인을 눌러 주세요.
        </ConfirmDialog>
      )}
    </section>
  )
}
