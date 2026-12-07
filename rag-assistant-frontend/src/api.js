const TOKEN_KEY = 'rag_token'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken(token) {
  if (token) localStorage.setItem(TOKEN_KEY, token)
}

async function request(url, options = {}) {
  const headers = { ...(options.headers || {}) }
  const token = getToken()
  if (token) headers['X-Token'] = token

  // JSON 请求显式声明 application/json；FormData 交给浏览器自动设置 multipart
  if (options.body && !(options.body instanceof FormData) && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json'
  }

  const resp = await fetch(url, { ...options, headers })
  const body = await resp.json().catch(() => ({}))
  if (body.code !== 0) {
    throw new Error(body.message || '请求失败')
  }
  return body.data
}

export const api = {
  login: (data) => request('/api/auth/login', { method: 'POST', body: JSON.stringify(data) }),
  register: (data) => request('/api/auth/register', { method: 'POST', body: JSON.stringify(data) }),
  me: () => request('/api/user/me'),
  uploadDoc: (formData) =>
    request('/api/docs/upload', { method: 'POST', body: formData, headers: {} }),
  listDocs: () => request('/api/docs'),
  listChunks: (id) => request(`/api/docs/${id}/chunks`),
  ask: (question, useRemoteLlm) => request('/api/chat/ask', { method: 'POST', body: JSON.stringify({ question, useRemoteLlm: !!useRemoteLlm }) }),
  history: () => request('/api/chat/history'),

  // 后台管理
  adminUsers: () => request('/api/admin/users'),
  updateUserRole: (id, role) => request(`/api/admin/users/${id}/role`, { method: 'PUT', body: JSON.stringify({ role }) }),
  adminDocs: (status) => request(status ? `/api/admin/docs?status=${status}` : '/api/admin/docs'),
  reviewDoc: (id, status) => request(`/api/admin/docs/${id}/review`, { method: 'PUT', body: JSON.stringify({ status }) }),
  adminStats: () => request('/api/admin/stats'),
  adminQa: (limit = 10) => request(`/api/admin/qa?limit=${limit}`)
}
