import { useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api.js'
import ConfirmDialog from './ConfirmDialog.jsx'
import Sheet, { SheetAction } from './Sheet.jsx'
import { useToast } from './Toast.jsx'

/** 글·공지의 점 세 개 메뉴. 고칠 수 있는 사람(쓴 사람, 방장·부방장)에게만 연다. */
export default function PostMenu({ post, open, onClose, onDeleted, children }) {
  const navigate = useNavigate()
  const toast = useToast()
  const [asking, setAsking] = useState(false)
  const [busy, setBusy] = useState(false)
  const notice = post.type === 'NOTICE'

  const remove = async () => {
    if (busy) return
    setBusy(true)
    try {
      await api.deletePost(post.id)
      toast(notice ? '공지를 삭제했어요.' : '글을 삭제했어요.')
      onDeleted(post)
    } catch (e) {
      toast(e.message)
    } finally {
      setBusy(false)
      setAsking(false)
    }
  }

  return (
    <>
      <Sheet open={open} onClose={onClose} title={notice ? '공지' : '글'}>
        {notice && <SheetAction onClick={() => navigate(`/g/${post.groupId}/write?edit=${post.id}`)}>수정</SheetAction>}
        {children}
        <SheetAction danger onClick={() => { onClose(); setAsking(true) }}>삭제</SheetAction>
      </Sheet>
      {asking && (
        <ConfirmDialog title={notice ? '공지를 삭제할까요?' : '글을 삭제할까요?'} okLabel="삭제" onOk={remove} onCancel={() => setAsking(false)}>
          {post.attendance ? '참석 체크와 댓글도 같이 지워지고 되돌릴 수 없어요.' : '댓글도 같이 지워지고 되돌릴 수 없어요.'}
        </ConfirmDialog>
      )}
    </>
  )
}
