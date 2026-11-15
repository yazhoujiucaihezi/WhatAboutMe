// 统一封装后端调用，方便后面换 baseURL 或加拦截器
const BASE = '/api'

async function request(path, options = {}) {
  const res = await fetch(BASE + path, {
    headers: { 'Content-Type': 'application/json' },
    ...options
  })
  if (!res.ok) {
    const text = await res.text().catch(() => '')
    throw new Error(`HTTP ${res.status} ${text}`)
  }
  return res.status === 204 ? null : res.json()
}

/** 批量投递一批通知，返回 { batchNo, total, created, reused, taskIds } */
export function createBatch(userId, noticeIds) {
  return request('/tasks/batch', {
    method: 'POST',
    body: JSON.stringify({ userId, noticeIds })
  })
}

/** 查询单条任务详情（含完整推理轨迹） */
export function getTask(taskId) {
  return request(`/tasks/${taskId}`)
}

/** 回答挂起任务的追问，唤醒继续推理 */
export function confirmTask(taskId, answer) {
  return request(`/tasks/${taskId}/confirm`, {
    method: 'POST',
    body: JSON.stringify({ answer })
  })
}

/** 触发离线评测，返回混淆矩阵报告 */
export function runEval() {
  return request('/eval/run', { method: 'POST' })
}
