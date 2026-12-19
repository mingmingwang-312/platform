// 카카오톡·인스타그램 같은 앱 안 브라우저 감지와 휴대폰 기본 브라우저로 열기.
// 앱 안 브라우저에서는 휴대폰 알림을 켤 수 없고, 홈 화면에 추가도 안 된다.
import { api } from './api.js'

const ua = () => navigator.userAgent || ''
export const isAndroid = () => /Android/i.test(ua())

/** 어느 앱 안 브라우저인지. 일반 브라우저면 null. */
export function inAppBrowser() {
  const u = ua()
  if (/KAKAOTALK/i.test(u)) return 'kakao'
  if (/Line\//i.test(u)) return 'line'
  if (/Instagram/i.test(u)) return 'instagram'
  if (/FBAN|FBAV|FB_IAB/i.test(u)) return 'facebook'
  if (/NAVER\(inapp|everytimeApp|DaumApps|BAND\//i.test(u)) return 'other'
  return null
}

/** 같은 계정으로 이어서 들어갈 수 있게 이어받기 코드를 붙인 지금 주소. */
export async function handoffUrl(path = window.location.pathname) {
  const url = new URL(path, window.location.origin)
  try {
    const { code } = await api.handoff()
    url.searchParams.set('handoff', code)
  } catch { /* 로그인 전이면 코드 없이 연다 */ }
  return url.href
}

/**
 * 휴대폰 기본 브라우저로 연다. 열 수 있으면 true.
 * 아이폰의 인스타그램·페이스북 등은 바로 열 방법이 없어서 false(안내 문구를 보여 준다).
 */
export async function openInBrowser() {
  const kind = inAppBrowser()
  const url = await handoffUrl()
  if (kind === 'kakao') {
    window.location.href = `kakaotalk://web/openExternal?url=${encodeURIComponent(url)}`
    return true
  }
  if (kind === 'line') {
    const u = new URL(url)
    u.searchParams.set('openExternalBrowser', '1')
    window.location.href = u.href
    return true
  }
  if (isAndroid()) {
    const u = new URL(url)
    window.location.href = `intent://${u.host}${u.pathname}${u.search}#Intent;scheme=https;S.browser_fallback_url=${encodeURIComponent(url)};end`
    return true
  }
  return false
}
