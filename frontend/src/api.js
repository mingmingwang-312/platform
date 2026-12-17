// Kotlin 서버와 통신하는 얇은 fetch 래퍼
const TOKEN_KEY = 'snapfeed.token'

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
  const res = await fetch(path, { method, headers, body: payload })
  if (res.status === 204) return null
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new ApiError(res.status, data?.message ?? '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.')
  return data
}

const qs = (params) => {
  const s = new URLSearchParams(Object.entries(params).filter(([, v]) => v !== undefined && v !== null)).toString()
  return s ? `?${s}` : ''
}

export const api = {
  signup: (username, password, displayName) => request('POST', '/api/auth/signup', { username, password, displayName }),
  login: (username, password) => request('POST', '/api/auth/login', { username, password }),
  logout: () => request('POST', '/api/auth/logout'),
  me: () => request('GET', '/api/auth/me'),

  feed: (scope, cursor) => request('GET', `/api/posts${qs({ scope, cursor })}`),
  post: (id) => request('GET', `/api/posts/${id}`),
  createPost: (formData) => request('POST', '/api/posts', formData),
  updatePost: (id, content) => request('PATCH', `/api/posts/${id}`, { content }),
  deletePost: (id) => request('DELETE', `/api/posts/${id}`),
  like: (id) => request('POST', `/api/posts/${id}/like`),
  unlike: (id) => request('DELETE', `/api/posts/${id}/like`),
  comments: (id) => request('GET', `/api/posts/${id}/comments`),
  addComment: (id, content) => request('POST', `/api/posts/${id}/comments`, { content }),
  deleteComment: (commentId) => request('DELETE', `/api/comments/${commentId}`),

  searchUsers: (q) => request('GET', `/api/users${qs({ q })}`),
  profile: (username) => request('GET', `/api/users/${username}`),
  userPosts: (username, cursor) => request('GET', `/api/users/${username}/posts${qs({ cursor })}`),
  updateMe: (formData) => request('PATCH', '/api/users/me', formData),
  follow: (username) => request('POST', `/api/users/${username}/follow`),
  unfollow: (username) => request('DELETE', `/api/users/${username}/follow`),
}
