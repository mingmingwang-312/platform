const palette = ['#e8590c', '#2b8a3e', '#1971c2', '#9c36b5', '#c2255c', '#0c8599', '#5f3dc4']

export default function Avatar({ user, size = 32 }) {
  const style = { width: size, height: size, fontSize: Math.round(size * 0.42) }
  if (user?.avatarUrl) {
    return <img className="avatar" src={user.avatarUrl} alt="" style={style} />
  }
  const name = user?.displayName || user?.username || '?'
  const color = palette[(user?.id ?? 0) % palette.length]
  return (
    <span className="avatar avatar-fallback" style={{ ...style, background: color }} aria-hidden="true">
      {name.slice(0, 1).toUpperCase()}
    </span>
  )
}
