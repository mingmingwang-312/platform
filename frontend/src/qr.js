/** 글 속에서 카카오페이 송금 주소만 골라낸다. 서버(PostService.isKakaoLink)와 같은 주소만 받는다. */
export function findPayLink(text) {
  for (const m of (text ?? '').matchAll(/https:\/\/[^\s<>"']+/gi)) {
    try {
      const { hostname } = new URL(m[0])
      if (hostname === 'kakaopay.com' || hostname.endsWith('.kakaopay.com') || hostname.endsWith('.kakao.com') || hostname === 'kko.to') return m[0]
    } catch { /* 주소가 아니면 넘어간다 */ }
  }
  return null
}

/** QR 이미지에 들어 있는 글자를 읽는다. 이미지는 서버로 보내지 않는다. */
export async function readQr(file) {
  const [{ default: jsQR }, bitmap] = await Promise.all([import('jsqr'), createImageBitmap(file)])
  // 휴대폰 화면 캡처는 커서 줄여서 먼저 읽고, 못 찾으면 더 크게 다시 읽는다.
  for (const max of [800, 1600]) {
    const scale = Math.min(1, max / Math.max(bitmap.width, bitmap.height))
    const canvas = document.createElement('canvas')
    canvas.width = Math.round(bitmap.width * scale)
    canvas.height = Math.round(bitmap.height * scale)
    const ctx = canvas.getContext('2d')
    ctx.fillStyle = '#fff'
    ctx.fillRect(0, 0, canvas.width, canvas.height)
    ctx.drawImage(bitmap, 0, 0, canvas.width, canvas.height)
    const { data, width, height } = ctx.getImageData(0, 0, canvas.width, canvas.height)
    const found = jsQR(data, width, height)
    if (found?.data) return found.data
    if (scale === 1) break
  }
  return null
}
