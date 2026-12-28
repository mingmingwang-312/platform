// Kotlin 서버와 통신하는 fetch 래퍼
import { API_BASE } from './config.js'
import { shrinkImage } from './image.js'

const TOKEN_KEY = 'moim.token'

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
}

export class ApiError extends Error {
  constructor(status, message) {
    super(message)
    this.status = status
  }
}

async function request(method, path, body) {
  const headers = {}
  const token = tokenStore.get()
  if (token) headers.Authorization = `Bearer ${token}`
  let payload
  if (body instanceof FormData) {
    payload = body
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }
  const res = await fetch(API_BASE + path, { method, headers, body: payload })
  if (res.status === 204) return null
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new ApiError(res.status, data?.message ?? '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.')
  return data
}

const qs = (params) => {
  const s = new URLSearchParams(Object.entries(params).filter(([, v]) => v !== undefined && v !== null && v !== '')).toString()
  return s ? `?${s}` : ''
}

export const api = {
  config: () => request('GET', '/api/config'),
  guest: (name) => request('POST', '/api/auth/guest', { name }),
  kakaoUrl: (redirectUri) => request('GET', `/api/auth/kakao/url${qs({ redirectUri })}`),
  kakaoLogin: (code, redirectUri) => request('POST', '/api/auth/kakao', { code, redirectUri }),
  logout: () => request('POST', '/api/auth/logout'),
  recover: (code) => request('POST', '/api/auth/recover', { code }),
  recoveryCode: () => request('GET', '/api/me/recovery'),
  rotateRecoveryCode: () => request('POST', '/api/me/recovery/rotate'),
  handoff: () => request('POST', '/api/auth/handoff'),
  useHandoff: (code) => request('POST', `/api/auth/handoff/${encodeURIComponent(code)}`),
  me: () => request('GET', '/api/me'),
  withdraw: (body) => request('POST', '/api/me/withdraw', body),
  updateMe: (body) => request('PATCH', '/api/me', body),
  unread: () => request('GET', '/api/me/unread'),

  myGroups: () => request('GET', '/api/groups'),
  createGroup: (body) => request('POST', '/api/groups', body),
  group: (id) => request('GET', `/api/groups/${id}`),
  updateGroup: (id, body) => request('PUT', `/api/groups/${id}`, body),
  deleteGroup: (id) => request('DELETE', `/api/groups/${id}`),
  endGroup: (id) => request('POST', `/api/groups/${id}/end`),
  reopenGroup: (id) => request('POST', `/api/groups/${id}/reopen`),
  leaveGroup: (id) => request('POST', `/api/groups/${id}/leave`),
  setGroupProfile: (id, body) => request('PUT', `/api/groups/${id}/profile`, body),
  readGroup: (id) => request('POST', `/api/groups/${id}/read`),
  rotateInvite: (id) => request('POST', `/api/groups/${id}/invite/rotate`),

  invite: (code) => request('GET', `/api/invites/${code}`),
  join: (code) => request('POST', `/api/invites/${code}/join`),

  meetups: (boardId) => request('GET', `/api/groups/${boardId}/meetups`),
  openMeetup: (boardId, body) => request('POST', `/api/groups/${boardId}/meetups`, body),
  meetup: (id) => request('GET', `/api/meetups/${id}`),
  joinMeetup: (id) => request('POST', `/api/meetups/${id}/join`),
  links: () => request('GET', '/api/links'),
  saveLink: (linkId, groupIds) => (linkId ? request('PUT', `/api/links/${linkId}`, { groupIds }) : request('POST', '/api/links', { groupIds })),
  deleteLink: (linkId) => request('DELETE', `/api/links/${linkId}`),

  members: (id) => request('GET', `/api/groups/${id}/members`),
  approve: (id, userId) => request('POST', `/api/groups/${id}/members/${userId}/approve`),
  reject: (id, userId) => request('POST', `/api/groups/${id}/members/${userId}/reject`),
  setRole: (id, userId, role) => request('PUT', `/api/groups/${id}/members/${userId}/role`, { role }),
  kick: (id, userId) => request('DELETE', `/api/groups/${id}/members/${userId}`),
  sendMessage: (id, userId, body, askProfile) => request('POST', `/api/groups/${id}/members/${userId}/message`, { body, askProfile }),

  feed: (id, filter) => request('GET', `/api/groups/${id}/posts${qs({ filter })}`),
  notices: (id, archived) => request('GET', `/api/groups/${id}/notices${qs({ archived })}`),
  createPost: (id, body) => request('POST', `/api/groups/${id}/posts`, body),
  upload: async (files) => {
    const fd = new FormData()
    const shrunk = await Promise.all(files.map(shrinkImage))
    shrunk.forEach((f) => fd.append('images', f))
    return request('POST', '/api/uploads', fd)
  },
  post: (postId) => request('GET', `/api/posts/${postId}`),
  updatePost: (postId, body) => request('PATCH', `/api/posts/${postId}`, body),
  deletePost: (postId) => request('DELETE', `/api/posts/${postId}`),
  like: (postId) => request('POST', `/api/posts/${postId}/like`),
  unlike: (postId) => request('DELETE', `/api/posts/${postId}/like`),
  comments: (postId) => request('GET', `/api/posts/${postId}/comments`),
  addComment: (postId, body, parentId) => request('POST', `/api/posts/${postId}/comments`, { body, parentId }),
  deleteComment: (commentId) => request('DELETE', `/api/comments/${commentId}`),
  vote: (postId, optionId) => request('PUT', `/api/posts/${postId}/vote`, { optionId }),
  unvote: (postId) => request('DELETE', `/api/posts/${postId}/vote`),
  attend: (postId, status) => request('PUT', `/api/posts/${postId}/attendance`, { status }),
  setCompanions: (postId, names) => request('PUT', `/api/posts/${postId}/companions`, { names }),
  feeSent: (postId, sent) => request('PUT', `/api/posts/${postId}/fee`, { sent }),
  confirmFee: (postId, userId, confirmed) => request('PUT', `/api/posts/${postId}/attendance/${userId}/fee`, { confirmed }),
  calendar: (from, to) => request('GET', `/api/calendar${qs({ from, to })}`),
  attendance: (postId) => request('GET', `/api/posts/${postId}/attendance`),

  notifications: () => request('GET', '/api/notifications'),
  readNotifications: () => request('POST', '/api/notifications/read'),
  messages: () => request('GET', '/api/messages'),
  readMessages: () => request('POST', '/api/messages/read'),

  kakaoMessage: () => request('GET', '/api/kakao-message'),
  kakaoMessageUrl: (redirectUri) => request('GET', `/api/kakao-message/url${qs({ redirectUri })}`),
  kakaoMessageOn: (code, redirectUri) => request('POST', '/api/kakao-message', { code, redirectUri }),
  kakaoMessageOff: () => request('DELETE', '/api/kakao-message'),
  kakaoMessageFriends: () => request('GET', '/api/kakao-message/friends'),

  kakaoFriends: (postId) => request('GET', `/api/posts/${postId}/kakao`),
  kakaoSend: (postId, userIds) => request('POST', `/api/posts/${postId}/kakao`, { userIds }),

  adminMe: () => request('GET', '/api/admin/me'),
  adminGroups: () => request('GET', '/api/admin/groups'),
  adminDeleteGroup: (id) => request('DELETE', `/api/admin/groups/${id}`),

  pushKey: () => request('GET', '/api/push/key'),
  pushSubscribe: (sub) => request('POST', '/api/push/subscribe', { endpoint: sub.endpoint, keys: sub.keys }),
  pushUnsubscribe: (endpoint) => request('POST', '/api/push/unsubscribe', { endpoint }),
}
