<script setup>
import { ref, computed, onUnmounted } from 'vue'
import { createBatch, getTask, confirmTask } from './api'

const userId = ref(1)
const noticeIdsText = ref('1,2,3')
const loading = ref(false)
const error = ref('')
const tasks = ref([])
const detail = ref(null)
const answer = ref('')

let timer = null
onUnmounted(() => timer && clearInterval(timer))

const STATUS = {
  PENDING: { text: '排队中', color: '#8A8A85' },
  RUNNING: { text: '推理中', color: '#378ADD' },
  WAITING_CONFIRM: { text: '等你确认', color: '#EF9F27' },
  DONE: { text: '已完成', color: '#5DCAA5' },
  FAILED: { text: '失败', color: '#F09595' }
}
const statusOf = (s) => STATUS[s] || { text: s, color: '#8A8A85' }

const terminal = computed(() =>
  tasks.value.length > 0 &&
  tasks.value.every((t) => t.status === 'DONE' || t.status === 'FAILED')
)

async function runBatch() {
  error.value = ''
  detail.value = null
  loading.value = true
  try {
    const ids = noticeIdsText.value
      .split(/[,，\s]+/)
      .map((s) => Number(s.trim()))
      .filter((n) => Number.isFinite(n) && n > 0)
    if (!ids.length) throw new Error('请填写至少一个通知 ID')

    const batch = await createBatch(userId.value, ids)
    tasks.value = batch.taskIds.map((id) => ({ id, status: 'PENDING', noticeTitle: '' }))
    poll(batch.taskIds)
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

// 轮询：后端是异步执行的，前端只需要等终态
function poll(ids) {
  timer && clearInterval(timer)
  timer = setInterval(async () => {
    try {
      const list = await Promise.all(ids.map((id) => getTask(id)))
      tasks.value = list
      if (list.every((t) => t.status === 'DONE' || t.status === 'FAILED')) {
        clearInterval(timer)
        timer = null
      }
    } catch (e) {
      error.value = e.message
      clearInterval(timer)
      timer = null
    }
  }, 1500)
}

async function openDetail(task) {
  answer.value = ''
  detail.value = await getTask(task.id)
}

async function submitAnswer() {
  if (!answer.value.trim() || !detail.value) return
  try {
    await confirmTask(detail.value.id, answer.value.trim())
    detail.value = await getTask(detail.value.id)
  } catch (e) {
    error.value = e.message
  }
}
</script>

<template>
  <div class="wrap">
    <header>
      <div>
        <h1>关我什么事</h1>
        <p class="sub">Only the notices that actually concern you.</p>
      </div>
      <div class="form">
        <input v-model.number="userId" type="number" min="1" placeholder="用户ID" />
        <input v-model="noticeIdsText" placeholder="通知ID，逗号分隔" />
        <button :disabled="loading" @click="runBatch">
          {{ loading ? '投递中…' : '一键筛选' }}
        </button>
      </div>
    </header>

    <p v-if="error" class="err">{{ error }}</p>

    <ul class="list">
      <li v-for="t in tasks" :key="t.id" class="card" @click="openDetail(t)">
        <div class="row">
          <span class="title">{{ t.noticeTitle || `通知 #${t.noticeId ?? t.id}` }}</span>
          <span class="pill" :style="{ color: statusOf(t.status).color }">
            {{ statusOf(t.status).text }}
          </span>
        </div>

        <div v-if="t.status === 'WAITING_CONFIRM'" class="ask">
          <span>需要你确认：{{ t.confirmQuestion }}</span>
        </div>

        <div v-if="t.card" class="result">
          <span :class="['verdict', t.card.applicable ? 'yes' : 'no']">
            {{ t.card.applicable ? '关我事' : '不关我事' }}
          </span>
          <span v-if="t.card.deadline" class="deadline">截止 {{ t.card.deadline }}</span>
          <p class="reason">{{ t.card.reason }}</p>
        </div>

        <p v-if="t.errorMsg" class="err">{{ t.errorMsg }}</p>
      </li>
    </ul>

    <p v-if="terminal" class="done-tip">全部完成，点任意一条看推理过程。</p>

    <!-- 详情抽屉 -->
    <div v-if="detail" class="drawer">
      <div class="drawer-head">
        <strong>{{ detail.noticeTitle }}</strong>
        <a v-if="detail.sourceUrl" :href="detail.sourceUrl" target="_blank">原文</a>
        <button @click="detail = null">关闭</button>
      </div>

      <div v-if="detail.status === 'WAITING_CONFIRM'" class="confirm-box">
        <p>{{ detail.confirmQuestion }}</p>
        <textarea v-model="answer" rows="3" placeholder="补充说明…" />
        <button @click="submitAnswer">提交并继续</button>
      </div>

      <div v-if="detail.card" class="card-detail">
        <p><b>结论：</b>{{ detail.card.applicable ? '适用' : '不适用' }} — {{ detail.card.reason }}</p>
        <p v-if="detail.card.deadline"><b>截止：</b>{{ detail.card.deadline }}</p>
        <p v-if="detail.card.materials?.length">
          <b>材料：</b>{{ detail.card.materials.join('、') }}
        </p>
        <blockquote v-for="(q, i) in detail.card.evidenceQuotes || []" :key="i">{{ q }}</blockquote>
      </div>

      <ol class="steps">
        <li v-for="s in detail.steps || []" :key="s.seq">
          <span class="seq">#{{ s.seq }} {{ s.phaseText }}</span>
          <span v-if="s.toolName" class="tool">{{ s.toolName }}</span>
          <p>{{ s.thought }}</p>
          <pre v-if="s.observation">{{ s.observation }}</pre>
        </li>
      </ol>
    </div>
  </div>
</template>

<style scoped>
.wrap {
  max-width: 880px;
  margin: 0 auto;
  padding: 32px 20px 80px;
  font-family: system-ui, -apple-system, 'Segoe UI', 'Microsoft YaHei', sans-serif;
  color: #e8e6e1;
}
header {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  align-items: flex-end;
  justify-content: space-between;
  margin-bottom: 24px;
}
h1 {
  margin: 0;
  font-size: 20px;
  font-weight: 500;
}
.sub {
  margin: 4px 0 0;
  font-size: 12px;
  color: #8a8a85;
}
.form {
  display: flex;
  gap: 8px;
}
input,
textarea {
  background: #1c1c1a;
  border: 1px solid #33332f;
  border-radius: 8px;
  padding: 8px 10px;
  color: inherit;
  font-size: 13px;
  outline: none;
}
input[type='number'] {
  width: 80px;
}
button {
  background: #26261f;
  border: 1px solid #3d3d36;
  color: #e8e6e1;
  border-radius: 8px;
  padding: 8px 14px;
  font-size: 13px;
  cursor: pointer;
}
button:disabled {
  opacity: 0.5;
  cursor: default;
}
.list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: grid;
  gap: 10px;
}
.card {
  border: 1px solid #2c2c2a;
  border-radius: 12px;
  padding: 14px 16px;
  cursor: pointer;
  background: #161615;
}
.card:hover {
  border-color: #3d3d36;
}
.row {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}
.title {
  font-size: 14px;
}
.pill {
  font-size: 12px;
  white-space: nowrap;
}
.ask {
  margin-top: 8px;
  font-size: 13px;
  color: #ef9f27;
}
.result {
  margin-top: 8px;
  font-size: 13px;
}
.verdict {
  padding: 2px 8px;
  border-radius: 6px;
  font-size: 12px;
  margin-right: 8px;
}
.verdict.yes {
  background: #0f2f28;
  color: #5dcaa5;
}
.verdict.no {
  background: #2a1b1b;
  color: #f09595;
}
.deadline {
  font-size: 12px;
  color: #8a8a85;
}
.reason {
  margin: 6px 0 0;
  color: #b4b2a9;
}
.err {
  color: #f09595;
  font-size: 13px;
}
.done-tip {
  margin-top: 16px;
  font-size: 13px;
  color: #8a8a85;
}
.drawer {
  position: sticky;
  bottom: 0;
  margin-top: 24px;
  border: 1px solid #3d3d36;
  border-radius: 12px;
  padding: 16px;
  background: #101010;
  max-height: 60vh;
  overflow: auto;
}
.drawer-head {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 12px;
}
.drawer-head a {
  color: #5dcaa5;
  font-size: 12px;
}
.drawer-head button {
  margin-left: auto;
}
.confirm-box {
  border: 1px solid #4a3a12;
  background: #1e1708;
  border-radius: 10px;
  padding: 12px;
  margin-bottom: 12px;
}
.confirm-box p {
  margin: 0 0 8px;
  font-size: 13px;
  color: #ef9f27;
}
.confirm-box textarea {
  width: 100%;
  box-sizing: border-box;
  margin-bottom: 8px;
}
blockquote {
  margin: 8px 0;
  padding: 8px 12px;
  border-left: 2px solid #3d3d36;
  color: #b4b2a9;
  font-size: 13px;
}
.steps {
  margin: 12px 0 0;
  padding-left: 18px;
  font-size: 13px;
}
.steps li {
  margin-bottom: 12px;
}
.seq {
  color: #8a8a85;
  font-size: 12px;
}
.tool {
  margin-left: 8px;
  font-size: 12px;
  color: #85b7eb;
}
.steps p {
  margin: 4px 0;
  color: #d3d1c7;
}
pre {
  margin: 6px 0 0;
  padding: 8px;
  background: #1c1c1a;
  border-radius: 6px;
  font-size: 12px;
  white-space: pre-wrap;
  color: #b4b2a9;
}
</style>
