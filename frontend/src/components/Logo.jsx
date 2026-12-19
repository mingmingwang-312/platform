// Gruping 로고 (A안 심볼 + 손으로 그린 ruping 워드마크).
// 원본 시안: 로고 캔버스 5차 1번. 색은 앱 팔레트(테라코타 G, 진한 갈색 얼굴·글자).
const G_PATH = 'M142.4 49.4 A66 66 0 1 0 166 100 L120 100'
const LETTERS = [
  [0, 'M0 166 L0 82 M0 116 C0 94 14 82 34 82'], // r
  [78, 'M0 82 L0 130 C0 152 12 166 27 166 C42 166 54 152 54 130 M54 82 L54 166'], // u
  [170, 'M0 82 L0 214', 'bowl'], // p
  [294, 'M0 82 L0 166', 'dot'], // i
  [332, 'M0 166 L0 82 M0 124 C0 98 12 82 27 82 C42 82 54 98 54 124 L54 166'], // n
  [424, 'M84 82 L84 178 C84 206 66 220 42 220 C25 220 11 213 4 202', 'bowl'], // g
]

function Mark({ g, face }) {
  return (
    <>
      <path d={G_PATH} fill="none" stroke={g} strokeWidth="26" strokeLinecap="round" strokeLinejoin="round" />
      {/* 점 눈 두 개, 오른쪽 위로 45° 기울인 얼굴 */}
      <g transform="translate(80 100) rotate(-45) scale(1.3)" fill={face}>
        <circle cx="-15" cy="-3" r="5.5" />
        <circle cx="15" cy="-3" r="5.5" />
      </g>
    </>
  )
}

export function LogoMark({ size = 32, g = '#A45F46', face = '#2B2420', title }) {
  return (
    <svg width={size} height={size} viewBox="18 18 164 164" role={title ? 'img' : undefined}
      aria-label={title} aria-hidden={title ? undefined : true}>
      <Mark g={g} face={face} />
    </svg>
  )
}

export function LogoWordmark({ height = 32, g = '#A45F46', ink = '#2B2420', title = 'Gruping' }) {
  return (
    <svg height={height} width={Math.round((height * 730) / 225)} viewBox="18 12 730 225" role="img" aria-label={title}>
      <Mark g={g} face={ink} />
      {LETTERS.map(([dx, d, extra]) => (
        <g key={dx} transform={`translate(${222 + dx} 0)`} fill="none" stroke={ink} strokeWidth="24" strokeLinecap="round" strokeLinejoin="round">
          <path d={d} />
          {extra === 'bowl' && <circle cx="42" cy="124" r="42" />}
          {extra === 'dot' && <circle cx="0" cy="40" r="13" fill={ink} stroke="none" />}
        </g>
      ))}
    </svg>
  )
}
