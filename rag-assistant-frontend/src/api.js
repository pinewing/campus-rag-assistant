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
  feedback: (qaId, rating, comment) => request('/api/chat/feedback', { method: 'POST', body: JSON.stringify({ qaId, rating, comment }) }),
  handoff: (qaId, reason) => request('/api/chat/handoff', { method: 'POST', body: JSON.stringify({ qaId, reason }) }),

  // 后台管理
  adminOverview: () => request('/api/admin/overview'),
  adminUsers: (keyword, role) => {
    const p = new URLSearchParams()
    if (keyword) p.set('keyword', keyword)
    if (role) p.set('role', role)
    const qs = p.toString()
    return request(qs ? `/api/admin/users?${qs}` : '/api/admin/users')
  },
  adminCreateUser: (data) => request('/api/admin/users', { method: 'POST', body: JSON.stringify(data) }),
  adminResetPassword: (id, password) => request(`/api/admin/users/${id}/password`, { method: 'PUT', body: JSON.stringify({ password }) }),
  adminSetUserStatus: (id, enabled) => request(`/api/admin/users/${id}/status`, { method: 'PUT', body: JSON.stringify({ enabled }) }),
  adminDeleteUser: (id) => request(`/api/admin/users/${id}`, { method: 'DELETE' }),
  updateUserRole: (id, role) => request(`/api/admin/users/${id}/role`, { method: 'PUT', body: JSON.stringify({ role }) }),
  adminDocs: (status) => request(status ? `/api/admin/docs?status=${status}` : '/api/admin/docs'),
  reviewDoc: (id, status) => request(`/api/admin/docs/${id}/review`, { method: 'PUT', body: JSON.stringify({ status }) }),
  adminDeleteDoc: (id) => request(`/api/admin/docs/${id}`, { method: 'DELETE' }),
  adminStats: () => request('/api/admin/stats'),
  adminQa: (keyword = '', limit = 20) => request(`/api/admin/qa?keyword=${encodeURIComponent(keyword)}&limit=${limit}`),

  // 学生学习中心
  explain: (question) => request(`/api/learn/explain?question=${encodeURIComponent(question)}`),
  recommend: (params) => {
    const q = new URLSearchParams()
    if (params.knowledge) q.set('knowledge', params.knowledge)
    if (params.subject) q.set('subject', params.subject)
    q.set('count', params.count || 5)
    return request(`/api/learn/recommend?${q.toString()}`)
  },
  submitPaper: (data) => request('/api/learn/submit', { method: 'POST', body: JSON.stringify(data) }),
  wrongBook: () => request('/api/learn/wrong-book'),
  learnReport: () => request('/api/learn/report'),
  mySubmissions: () => request('/api/learn/submissions'),

  // 教师工作台
  lessonPlan: (data) => request('/api/teach/lesson-plan', { method: 'POST', body: JSON.stringify(data) }),
  syllabus: (data) => request('/api/teach/syllabus', { method: 'POST', body: JSON.stringify(data) }),
  courseware: (data) => request('/api/teach/courseware', { method: 'POST', body: JSON.stringify(data) }),
  questions: (subject) => request(subject ? `/api/teach/questions?subject=${encodeURIComponent(subject)}` : '/api/teach/questions'),
  createQuestion: (data) => request('/api/teach/questions', { method: 'POST', body: JSON.stringify(data) }),
  createPaper: (data) => request('/api/teach/papers', { method: 'POST', body: JSON.stringify(data) }),
  listPapers: () => request('/api/teach/papers'),
  paperDetail: (id) => request(`/api/teach/papers/${id}`),
  paperSubmissions: (id) => request(`/api/teach/papers/${id}/submissions`),
  confirmSubmission: (id, scores) => request(`/api/teach/submissions/${id}/confirm`, { method: 'POST', body: JSON.stringify({ scores }) }),
  classStats: () => request('/api/teach/class-stats'),
  hotQuestions: (days = 1) => request(`/api/teach/hot-questions?days=${days}`),
  entryInfo: (port = 5173) => request(`/api/teach/entry-info?port=${port}`),
  metrics: (days = 7) => request(`/api/teach/metrics?days=${days}`),
  reviewSamples: (days = 30, limit = 10) => request(`/api/teach/review-samples?days=${days}&limit=${limit}`),
  submitReview: (data) => request('/api/teach/review', { method: 'POST', body: JSON.stringify(data) }),
  weeklyReport: (days = 7) => request(`/api/teach/weekly-report?days=${days}`),
  downloadWeeklyReport: async (days = 7) => {
    const token = getToken()
    const resp = await fetch(`/api/teach/weekly-report.md?days=${days}`, {
      headers: token ? { 'X-Token': token } : {}
    })
    if (!resp.ok) throw new Error('周报生成失败，请确认已用教师账号登录')
    return resp.blob()
  },
  exportQuestionLog: async (days = 7) => {
    const token = getToken()
    const resp = await fetch(`/api/teach/question-log?days=${days}`, {
      headers: token ? { 'X-Token': token } : {}
    })
    if (!resp.ok) throw new Error('导出失败，请确认已用教师账号登录')
    return resp.blob()
  },

  // 校园服务
  campusCategories: () => request('/api/campus/categories'),
  campusFaq: (q, category) => {
    const p = new URLSearchParams()
    if (q) p.set('q', q)
    if (category) p.set('category', category)
    return request(`/api/campus/faq?${p.toString()}`)
  },
  createTicket: (data) => request('/api/campus/tickets', { method: 'POST', body: JSON.stringify(data) }),
  myTickets: () => request('/api/campus/tickets'),
  allTickets: () => request('/api/campus/tickets/all'),
  updateTicket: (id, data) => request(`/api/campus/tickets/${id}`, { method: 'PUT', body: JSON.stringify(data) }),

  // 科研与写作
  researchSearch: (q, kind) => {
    const p = new URLSearchParams()
    if (q) p.set('q', q)
    if (kind) p.set('kind', kind)
    return request(`/api/research/search?${p.toString()}`)
  },
  citation: (data) => request('/api/research/citation', { method: 'POST', body: JSON.stringify(data) }),
  formatCheck: (text) => request('/api/research/check', { method: 'POST', body: JSON.stringify({ text }) }),
  polish: (text) => request('/api/research/polish', { method: 'POST', body: JSON.stringify({ text }) })
}
