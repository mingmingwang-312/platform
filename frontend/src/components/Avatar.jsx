import { mediaUrl } from '../config.js'

export default function Avatar({ user, size = 36, square = false }) {
  const style = {
    width: size,
    height: size,
    borderRadius: square ? 10 : '50%',
    background: user?.color ?? '#C7C4C1',
    fontSize: Math.round(size * 0.4),
  }
  if (user?.profileImageUrl) {
    return <img className="avatar" src={mediaUrl(user.profileImageUrl)} alt="" style={style} />
  }
  const letter = !user?.name ? '' : user.guest && /^[ㄱ-ㅎㅏ-ㅣ?.!~]+$/.test(user.name) ? '?' : user.name[0]
  return (
    <span className="avatar" style={style} aria-hidden="true">
      {letter}
    </span>
  )
}

export function AvatarStack({ users = [], size = 26 }) {
  return (
    <span className="avatar-stack">
      {users.slice(0, 3).map((u, i) => (
        <span key={u?.id ?? i} style={{ marginLeft: i ? -8 : 0 }}>
          <Avatar user={u} size={size} />
        </span>
      ))}
    </span>
  )
}
