import { useState } from 'react'
import { api } from '../api.js'
import ConfirmDialog from './ConfirmDialog.jsx'
import Sheet, { SheetAction } from './Sheet.jsx'
import { useToast } from './Toast.jsx'

/** 게시판에 보이는 소모임의 점 세 개 메뉴. 연 사람과 게시판 방의 방장·부방장에게만 연다. */
export default function MeetupMenu({ meetup, onClose, onDeleted }) {
  const toast = useToast()
  const [asking, setAsking] = useState(false)
  const [busy, setBusy] = useState(false)

  const remove = async () => {
    if (busy) return
    setBusy(true)
    try {
      await api.deleteGroup(meetup.id)
      toast('소모임을 지웠어요.')
      onDeleted(meetup)
    } catch (e) {
      toast(e.message)
      onClose()
    }
  }

  if (asking) {
    return (
      <ConfirmDialog title="소모임을 지울까요?" okLabel="지우기" onOk={remove} onCancel={onClose}>
        '{meetup.name}'에 올라온 글과 사진, 참석 명단, 회비 기록도 모두 지워지고 되돌릴 수 없어요.
      </ConfirmDialog>
    )
  }
  return (
    <Sheet open onClose={onClose} title={meetup.name}>
      <SheetAction danger onClick={() => setAsking(true)}>소모임 지우기</SheetAction>
    </Sheet>
  )
}
