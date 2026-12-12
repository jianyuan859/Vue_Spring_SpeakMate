// api.js —— 后端接口的统一封装（路径、错误处理只写一遍）
const BASE = '/api'

export async function request(path, options = {}) {
  const res = await fetch(BASE + path, {
    headers: { 'Content-Type': 'application/json' },
    ...options
  })
  const data = await res.json().catch(() => ({}))
  if (!res.ok) throw new Error(data.message || data.error || `请求失败 ${res.status}`)
  return data
}

export const api = {
  health: () => request('/health'),
  languages: () => request('/languages'),
  createSession: (body) => request('/sessions', { method: 'POST', body: JSON.stringify(body) }),
  listSessions: (userName) => request(`/sessions?userName=${encodeURIComponent(userName || '')}`),
  sessionMeta: (id) => request(`/sessions/${id}`),
  sessionDetail: (id) => request(`/sessions/${id}/detail`),
  deleteSession: (id) => request(`/sessions/${id}`, { method: 'DELETE' }),
  send: (id, content) => request(`/sessions/${id}/messages`, {
    method: 'POST',
    body: JSON.stringify({ content })
  }),
  history: (id) => request(`/sessions/${id}/messages`),
  scores: (id) => request(`/sessions/${id}/scores`),
  summary: (id) => request(`/sessions/${id}/summary`),
  profile: (userName) => request(`/profile?userName=${encodeURIComponent(userName || '')}`),
  translate: (body) => request('/translate', { method: 'POST', body: JSON.stringify(body) }),
  llmStatus: () => request('/settings/llm'),
  llmSave: (body) => request('/settings/llm', { method: 'POST', body: JSON.stringify(body) }),
  llmTest: () => request('/settings/llm/test', { method: 'POST' })
}
