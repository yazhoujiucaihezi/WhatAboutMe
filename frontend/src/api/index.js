// 统一请求层：所有接口都从这里出去，页面里不出现 fetch
const BASE = '/api'

/** 统一错误类型，带业务码，页面可据此区分「重复提交」「参数错」「服务挂了」 */
export class ApiError extends Error {
  constructor(message, { code = null, status = 0 } = {}) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
  }
}

// 后端 Result 的 code 目前有两种口径（"OK" 与 0），这里都认，避免前后端对不上
const isOk = (code) => code === 'OK' || code === 0 || code === true || code === 'SUCCESS'

async function request(path, { method = 'GET', body, query } = {}) {
  let url = BASE + path
  if (query) {
    const qs = new URLSearchParams()
    Object.entries(query).forEach(([k, v]) => {
      if (v !== undefined && v !== null && v !== '') qs.append(k, v)
    })
    const s = qs.toString()
    if (s) url += `?${s}`
  }

  const init = { method, headers: { 'Content-Type': 'application/json' } }
  if (body !== undefined) init.body = JSON.stringify(body)

  let res
  try {
    res = await fetch(url, init)
  } catch (e) {
    throw new ApiError('连不上后端，请确认 8080 端口已启动', { status: 0 })
  }

  if (res.status === 204) return null

  const text = await res.text()
  let payload = null
  if (text) {
    try {
      payload = JSON.parse(text)
    } catch (e) {
      // 走到这里通常是没配 GlobalExceptionHandler，Spring 回了 HTML 错误页
      throw new ApiError(`响应不是 JSON（HTTP ${res.status}）`, { status: res.status })
    }
  }

  if (payload && typeof payload === 'object' && 'code' in payload) {
    if (!isOk(payload.code)) {
      throw new ApiError(payload.message || payload.msg || `请求失败（code=${payload.code}）`, {
        code: payload.code,
        status: res.status
      })
    }
    return payload.data
  }

  // 兼容还没包 Result 的接口
  if (!res.ok) throw new ApiError(`HTTP ${res.status}`, { status: res.status })
  return payload
}

/** 任务状态与中文文案（与后端 TaskStatus 保持一致） */
export const STATUS_META = {
  PENDING: { text: '排队中', cls: 'st-pending' },
  RUNNING: { text: '研判中', cls: 'st-running' },
  WAITING_CONFIRM: { text: '待补充确认', cls: 'st-waiting' },
  DONE: { text: '已完成', cls: 'st-done' },
  FAILED: { text: '失败', cls: 'st-failed' }
}

/** 轨迹阶段与配色 */
export const PHASE_META = {
  PLAN: { text: '条件拆解', cls: 'ph-plan' },
  TOOL_CALL: { text: '工具调用', cls: 'ph-tool' },
  ASK_USER: { text: '追问用户', cls: 'ph-ask' },
  FINISH: { text: '结案', cls: 'ph-finish' },
  REJECT: { text: '校验打回', cls: 'ph-reject' }
}

/** cardJson 可能以字符串返回（库里是 TEXT），统一转成对象 */
export function parseCard(raw) {
  if (!raw) return null
  if (typeof raw === 'object') return raw
  try {
    return JSON.parse(raw)
  } catch (e) {
    return null
  }
}

export const api = {
  // ---- 学生 ----
  listUsers: () => request('/users'),
  createUser: (payload) => request('/users', { method: 'POST', body: payload }),

  // ---- 通知 ----
  listNotices: (keyword) => request('/notices', { query: { keyword } }),
  getNotice: (id) => request(`/notices/${id}`),
  createNotice: (payload) => request('/notices', { method: 'POST', body: payload }),
  syncNotices: (url, limit) => request('/notices/crawler/sync', { method: 'POST', query: { url, limit } }),

  // ---- 任务 ----
  listTasks: (userId) => request('/tasks', { query: { userId } }),
  getTask: (taskId) => request(`/tasks/${taskId}`),
  createTasks: (userId, noticeIds) => request('/tasks', { method: 'POST', body: { userId, noticeIds } }),
  getSteps: (taskId) => request(`/tasks/${taskId}/steps`),
  confirmTask: (taskId, answer) => request(`/tasks/${taskId}/confirm`, { method: 'POST', body: { answer } }),
  retryTask: (taskId) => request(`/tasks/${taskId}/retry`, { method: 'POST' }),

  // ---- 评测 ----
  runEval: () => request('/eval/run', { method: 'POST' }),
  resetAll30: () => request('/notices/reset-all-30', { method: 'POST' }),

  // ---- 校规知识库 (Agentic RAG) ----
  getKnowledgeStats: () => request('/knowledge/stats'),
  ingestKnowledge: (docName, content) =>
    request('/knowledge/ingest', { method: 'POST', body: { docName, content } }),
  searchKnowledge: (q, topK = 3) =>
    request('/knowledge/search', { query: { q, topK } })
}
