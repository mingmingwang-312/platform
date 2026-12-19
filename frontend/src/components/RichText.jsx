/** @이름 을 강조해서 보여 준다. names: 모임 멤버 이름 목록(없으면 @뒤 한 단어). */
export default function RichText({ text, className, lead }) {
  if (!text && !lead) return null
  const parts = (text ?? '').split(/(@[^\s@]+)/g)
  return (
    <p className={className}>
      {lead && <><span className="post-lead">{lead}</span>{text ? ' ' : ''}</>}
      {parts.map((part, i) =>
        part.startsWith('@') ? <span key={i} className="mention">{part}</span> : part,
      )}
    </p>
  )
}
