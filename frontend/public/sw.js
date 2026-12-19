// Gruping 서비스 워커: 앱을 보고 있지 않을 때도 휴대폰 알림(공지 등록·수정)을 띄운다.
self.addEventListener('install', () => self.skipWaiting())
self.addEventListener('activate', (event) => event.waitUntil(self.clients.claim()))

self.addEventListener('push', (event) => {
  let data = {}
  try { data = event.data ? event.data.json() : {} } catch { data = { body: event.data?.text() } }
  const title = data.title || 'Gruping'
  event.waitUntil(self.registration.showNotification(title, {
    body: data.body || '새 알림이 있어요.',
    icon: '/icon-192.png',
    badge: '/icon-192.png',
    tag: data.tag || undefined,
    renotify: Boolean(data.tag),
    data: { url: data.url || '/' },
  }))
})

self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const url = new URL(event.notification.data?.url || '/', self.location.origin).href
  event.waitUntil((async () => {
    const list = await self.clients.matchAll({ type: 'window', includeUncontrolled: true })
    for (const client of list) {
      if (new URL(client.url).origin === self.location.origin) {
        await client.focus()
        if ('navigate' in client) return client.navigate(url)
        return undefined
      }
    }
    return self.clients.openWindow(url)
  })())
})

// 구독이 바뀌면(브라우저가 키를 갱신) 다음에 앱을 열 때 다시 등록되므로 여기서는 따로 처리하지 않는다.
