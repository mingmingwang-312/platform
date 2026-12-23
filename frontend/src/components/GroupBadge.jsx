import { mediaUrl } from '../config.js'

/** 모임 아이콘. 이모지나 사진을 정하지 않았으면 이름 첫 글자를 보여 준다. */
export default function GroupBadge({ group, current = false, size = 36 }) {
  const { icon, name } = group
  const style = { width: size, height: size, fontSize: Math.round(size * (icon ? 0.55 : 0.42)) }
  if (icon?.startsWith('/uploads/') || icon?.startsWith('blob:')) {
    return <img className="group-badge" src={mediaUrl(icon)} alt="" style={style} />
  }
  return <span className={`group-badge ${current ? 'current' : ''}`} style={style} aria-hidden="true">{icon || name?.[0]}</span>
}
