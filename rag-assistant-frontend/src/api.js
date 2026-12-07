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
  ask: (question) => request('/api/chat/ask', { method: 'POST', body: JSON.stringify({ question }) }),
  history: () => request('/api/chat/history')
}
