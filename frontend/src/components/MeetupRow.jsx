import { Link } from 'react-router'
import { shortDateTime } from '../format.js'
import GroupBadge from './GroupBadge.jsx'
import { LinkIcon, MoreIcon } from './Icons.jsx'

/** 게시판에 보이는 소모임 한 줄. 참여 중이면 바로 모임방으로, 아니면 참여 전 화면으로 간다. */
export default function MeetupRow({ m, onMenu }) {
  const joined = m.myStatus === 'ACTIVE'
  const mark = m.mine ? '내가 열었어요' : joined ? '참여 중' : m.myStatus === 'PENDING' ? '승인 대기' : null
  const sub = [m.eventAt ? shortDateTime(m.eventAt) : '날짜 미정', m.placeName].filter(Boolean).join(' · ')
  return (
    <div className={`meetup-row ${m.fromRoom ? 'from-room' : ''} ${m.past ? 'past' : ''}`}>
      <Link to={joined ? `/g/${m.id}` : `/m/${m.id}`} className="meetup-link">
        <GroupBadge group={m} size={48} />
        <span className="col grow min0">
          {m.fromRoom && <span className="room-from"><LinkIcon width={14} height={14} /><span className="ellipsis">{m.fromRoom}에서 연 소모임</span></span>}
          <span className="strong text-17 ellipsis">{m.name}</span>
          <span className="text-14 muted ellipsis">{sub}</span>
        </span>
        <span className="meetup-side">
          <span className="text-14 tabular">{m.capacity ? `${m.going}/${m.capacity}명` : `${m.going}명`}</span>
          {mark && <span className="pill green">{mark}</span>}
        </span>
      </Link>
      {m.canDelete && <button className="icon-btn muted meetup-more" aria-label={`${m.name} 메뉴`} onClick={() => onMenu(m)}><MoreIcon /></button>}
    </div>
  )
}
