// 휴대폰 알림(웹 푸시) 켜기·끄기
import { api } from './api.js'
import { inAppBrowser } from './inapp.js'

const DISMISS_KEY = 'gruping.pushPromptHidden'

export const isIOS = () => /iPad|iPhone|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1)
export const isStandalone = () => window.matchMedia?.('(display-mode: standalone)').matches || navigator.standalone === true
const supported = () => 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window

export function registerServiceWorker() {
  if (!('serviceWorker' in navigator)) return
  window.addEventListener('load', () => navigator.serviceWorker.register('/sw.js').catch(() => {}))
}

/**
 * 지금 이 기기의 알림 상태.
 * on: 켜짐 / off: 켤 수 있음 / denied: 차단됨 / inapp: 카카오톡 등 앱 안 브라우저 /
 * ios-install: 아이폰은 홈 화면에 추가해야 함 / unsupported: 이 브라우저는 안 됨
 */
export async function pushState() {
  if (inAppBrowser()) return 'inapp'
  if (isIOS() && !isStandalone()) return 'ios-install'
  if (!supported()) return 'unsupported'
  if (Notification.permission === 'denied') return 'denied'
  const reg = await navigator.serviceWorker.getRegistration()
  const sub = await reg?.pushManager.getSubscription()
  return sub && Notification.permission === 'granted' ? 'on' : 'off'
}

const toKey = (b64) => {
  const s = atob(b64.replace(/-/g, '+').replace(/_/g, '/') + '='.repeat((4 - (b64.length % 4)) % 4))
  return Uint8Array.from(s, (c) => c.charCodeAt(0))
}

export async function enablePush() {
  const permission = await Notification.requestPermission()
  if (permission !== 'granted') return permission === 'denied' ? 'denied' : 'off'
  const reg = await navigator.serviceWorker.register('/sw.js')
  await navigator.serviceWorker.ready
  const { publicKey } = await api.pushKey()
  let sub = await reg.pushManager.getSubscription()
  // 서버 키가 바뀌었으면 새로 구독한다.
  const current = sub?.options?.applicationServerKey
  if (sub && current && btoa(String.fromCharCode(...new Uint8Array(current))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '') !== publicKey) {
    await sub.unsubscribe()
    sub = null
  }
  if (!sub) sub = await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: toKey(publicKey) })
  await api.pushSubscribe(sub.toJSON())
  return 'on'
}

export async function disablePush() {
  const reg = await navigator.serviceWorker.getRegistration()
  const sub = await reg?.pushManager.getSubscription()
  if (sub) {
    await api.pushUnsubscribe(sub.endpoint).catch(() => {})
    await sub.unsubscribe().catch(() => {})
  }
  return 'off'
}

/** 로그인한 사람이 바뀌었거나 서버 DB가 새로 만들어졌을 때를 대비해, 켜져 있으면 서버에 다시 알려 둔다. */
export async function syncPush() {
  if (!supported() || Notification.permission !== 'granted') return
  const reg = await navigator.serviceWorker.getRegistration()
  const sub = await reg?.pushManager.getSubscription()
  if (sub) await api.pushSubscribe(sub.toJSON()).catch(() => {})
}

/** 로그아웃할 때 이 기기로 다른 사람 알림이 오지 않게 구독을 지운다. */
export async function forgetPush() {
  if (!supported()) return
  await disablePush().catch(() => {})
}

export const promptHidden = () => localStorage.getItem(DISMISS_KEY) === '1'
export const hidePrompt = () => localStorage.setItem(DISMISS_KEY, '1')
