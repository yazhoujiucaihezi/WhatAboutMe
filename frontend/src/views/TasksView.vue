<script setup>
import { computed, inject, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { api, STATUS_META, parseCard } from '../api'

const router = useRouter()
const { userId } = inject('session')

const tasks = ref([])
const loading = ref(false)
const error = ref('')
const selected = ref(null)
const answer = ref('')
const submitting = ref(false)
const retrying = ref(false)
const users = ref([])
const activeFilter = ref('ALL')

const currentUser = computed(() => users.value.find(u => u.id === userId.value) || null)

async function loadUsers() {
  try {
    const list = await api.listUsers()
    users.value = Array.isArray(list) ? list : []
  } catch (e) {}
}

let timer = null

const meta = (t) => {
  if (!t) return { text: '—', cls: '' }
  if (typeof t === 'string') {
    return STATUS_META[t] || { text: t, cls: '' }
  }
  if (t.status === 'DONE') {
    const card = t.card || parseCard(t.cardJson)
    if (card && card.applicable === true) {
      return { text: '✓ 适用', cls: 'st-applicable' }
    } else if (card && card.applicable === false) {
      return { text: '✕ 不适用', cls: 'st-not-applicable' }
    }
    return { text: '已完成', cls: 'st-done' }
  }
  return STATUS_META[t.status] || { text: t.status || '—', cls: '' }
}
const hasActive = computed(() =>
  tasks.value.some((t) => t.status === 'PENDING' || t.status === 'RUNNING')
)

// 各状态计数
const statusCounts = computed(() => {
  const c = { ALL: tasks.value.length, APPLICABLE: 0, NOT_APPLICABLE: 0, RUNNING: 0, WAITING_CONFIRM: 0, FAILED: 0 }
  tasks.value.forEach(t => {
    if (t.status === 'PENDING' || t.status === 'RUNNING') c.RUNNING++
    else if (t.status === 'WAITING_CONFIRM') c.WAITING_CONFIRM++
    else if (t.status === 'FAILED') c.FAILED++
    else if (t.status === 'DONE') {
      const card = t.card || parseCard(t.cardJson)
      if (card && card.applicable === true) c.APPLICABLE++
      else c.NOT_APPLICABLE++
    }
  })
  return c
})

// 根据顶部筛选标签过滤
const filteredTasks = computed(() => {
  if (activeFilter.value === 'ALL') return tasks.value
  if (activeFilter.value === 'APPLICABLE') {
    return tasks.value.filter(t => t.status === 'DONE' && (t.card?.applicable === true || parseCard(t.cardJson)?.applicable === true))
  }
  if (activeFilter.value === 'NOT_APPLICABLE') {
    return tasks.value.filter(t => t.status === 'DONE' && (t.card?.applicable === false || parseCard(t.cardJson)?.applicable === false))
  }
  if (activeFilter.value === 'RUNNING') {
    return tasks.value.filter(t => t.status === 'PENDING' || t.status === 'RUNNING')
  }
  return tasks.value.filter(t => t.status === activeFilter.value)
})

async function load(quiet = false) {
  if (!userId.value) return
  if (!quiet) loading.value = true
  try {
    const list = await api.listTasks(userId.value)
    tasks.value = (Array.isArray(list) ? list : []).map((t) => ({
      ...t,
      card: parseCard(t.cardJson || t.card)
    }))
    // 选中项跟着列表刷新，避免右侧面板显示过期数据
    if (selected.value) {
      selected.value = tasks.value.find((t) => t.id === selected.value.id) || null
    } else if (tasks.value.length && !selected.value) {
      // 默认选中第一条任务
      selected.value = tasks.value[0]
    }
  } catch (e) {
    error.value = e.message
  } finally {
    if (!quiet) loading.value = false
  }
  syncPolling()
}

function syncPolling() {
  if (hasActive.value) {
    if (!timer) timer = setInterval(() => load(true), 1500)
  } else {
    stopPolling()
  }
}

function stopPolling() {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

async function submitAnswer() {
  if (!selected.value || !answer.value.trim()) return
  submitting.value = true
  error.value = ''
  try {
    await api.confirmTask(selected.value.id, answer.value.trim())
    answer.value = ''
    await load()
  } catch (e) {
    if (e.code === 409) {
      error.value = '这条任务已经处理过了，已刷新最新状态'
      await load()
    } else {
      error.value = e.message
    }
  } finally {
    submitting.value = false
  }
}

async function retry(t) {
  if (!t || retrying.value) return
  retrying.value = true
  error.value = ''
  try {
    await api.retryTask(t.id)
    await load()
  } catch (e) {
    error.value = e.message || '重试失败'
  } finally {
    retrying.value = false
  }
}

onMounted(() => {
  loadUsers()
  if (userId.value) load()
})

onUnmounted(stopPolling)

watch(userId, () => {
  tasks.value = []
  selected.value = null
  stopPolling()
  loadUsers()
  if (userId.value) load()
})
</script>

<template>
  <div style="display: flex; flex-direction: column; height: 100%; overflow: hidden;">
    <!-- 顶部上下文栏 (与通知库保持统一的 46px 深度石板底色) -->
    <div class="student-strip">
      <div style="display: flex; align-items: center; gap: 8px;">
        <span class="strip-label" style="font-weight: 600; color: var(--text-main);">研判工作台</span>
        <span class="glass-pill">
          {{ currentUser ? `${currentUser.name} · ${currentUser.major || '计算机科学与技术'}` : `学生 ${userId ?? '未选择'}` }}
        </span>
      </div>

      <!-- 轮询状态指示胶囊 -->
      <div class="strip-tags">
        <span v-if="hasActive" class="glass-pill highlight">
          <span class="status-pulse-dot"></span>
          每 1.5 秒自动刷新中
        </span>
        <span v-else class="glass-pill">
          <span class="status-dot is-neutral"></span>
          轮询已停止
        </span>
      </div>

      <!-- 右侧手动刷新幽灵按钮 -->
      <div style="margin-left: auto;">
        <button class="btn sm outline" :disabled="loading" @click="load()">
          <svg
            width="12"
            height="12"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            :class="{ 'animate-spin': loading }"
          >
            <path d="M21.5 2v6h-6M21.34 15.57a10 10 0 1 1-.57-8.38l5.67-5.67"></path>
          </svg>
          {{ loading ? '刷新中…' : '手动刷新' }}
        </button>
      </div>
    </div>

    <!-- 规范的语义异常提示横幅 (带 AlertCircle 图标与右侧重试按钮) -->
    <div v-if="error" class="error-banner">
      <div style="display: flex; align-items: center; gap: 8px;">
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="12" cy="12" r="10"></circle>
          <line x1="12" y1="8" x2="12" y2="12"></line>
          <line x1="12" y1="16" x2="12.01" y2="16"></line>
        </svg>
        <span>{{ error }}</span>
      </div>
      <div style="display: flex; align-items: center; gap: 10px; margin-left: auto;">
        <button class="btn sm outline" style="border-color: rgba(244, 63, 94, 0.3); color: #fda4af;" @click="load()">
          重试
        </button>
        <button style="background: none; border: none; color: #fda4af; cursor: pointer; font-size: 14px;" @click="error = ''">
          ✕
        </button>
      </div>
    </div>

    <!-- 全高无缝分屏 (Master-Detail) -->
    <div class="workbench">
      <!-- 左侧 Master 任务列表栏 (40%, #0D0E10) -->
      <aside class="master-pane" style="width: 40%; min-width: 360px; max-width: 500px;">
        <!-- 状态过滤小标签栏 -->
        <div class="master-toolbar" style="gap: 6px; padding: 10px 14px; overflow-x: auto;">
          <button
            class="filter-pill"
            :class="{ active: activeFilter === 'ALL' }"
            @click="activeFilter = 'ALL'"
          >
            全部 {{ statusCounts.ALL }}
          </button>
          <button
            class="filter-pill"
            :class="{ active: activeFilter === 'APPLICABLE' }"
            @click="activeFilter = 'APPLICABLE'"
          >
            适用 {{ statusCounts.APPLICABLE }}
          </button>
          <button
            class="filter-pill"
            :class="{ active: activeFilter === 'NOT_APPLICABLE' }"
            @click="activeFilter = 'NOT_APPLICABLE'"
          >
            不适用 {{ statusCounts.NOT_APPLICABLE }}
          </button>
          <button
            class="filter-pill"
            :class="{ active: activeFilter === 'RUNNING' }"
            @click="activeFilter = 'RUNNING'"
          >
            进行中 {{ statusCounts.RUNNING }}
          </button>
          <button
            class="filter-pill"
            :class="{ active: activeFilter === 'WAITING_CONFIRM' }"
            @click="activeFilter = 'WAITING_CONFIRM'"
          >
            待确认 {{ statusCounts.WAITING_CONFIRM }}
          </button>
          <button
            class="filter-pill"
            :class="{ active: activeFilter === 'FAILED' }"
            @click="activeFilter = 'FAILED'"
          >
            失败 {{ statusCounts.FAILED }}
          </button>
        </div>

        <!-- 任务列表滚动区 -->
        <div class="master-list-wrapper">
          <div class="master-list">
            <!-- 未选学生空状态 -->
            <div v-if="!userId" class="task-empty-pane">
              <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
                <circle cx="12" cy="7" r="4"></circle>
                <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"></path>
              </svg>
              <div class="empty-title">尚未选择学生视角</div>
              <p class="empty-sub">前往通知库选择学生视角后再发起研判任务</p>
              <RouterLink to="/notices" class="btn sm outline accent-border mt12">
                前往通知库选学生 →
              </RouterLink>
            </div>

            <!-- 加载态 -->
            <div v-else-if="loading && !tasks.length" class="master-list">
              <div v-for="i in 5" :key="i" class="skeleton-row">
                <div class="skeleton-line title" :style="{ width: (60 + i * 4) + '%' }"></div>
                <div class="skeleton-line meta" :style="{ width: (30 + i * 3) + '%' }"></div>
              </div>
            </div>

            <!-- 任务为空时的空状态引导 -->
            <div v-else-if="!filteredTasks.length" class="task-empty-pane">
              <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
                <rect x="3" y="3" width="18" height="18" rx="2" ry="2"></rect>
                <line x1="3" y1="9" x2="21" y2="9"></line>
                <line x1="9" y1="21" x2="9" y2="9"></line>
              </svg>
              <div class="empty-title">暂无研判任务</div>
              <p class="empty-sub">在通知库勾选通知即可批量发起条件核验</p>
              <RouterLink to="/notices" class="btn sm outline accent-border mt12">
                前往通知库发起研判 →
              </RouterLink>
            </div>

            <!-- 任务行流 -->
            <div
              v-for="t in filteredTasks"
              :key="t.id"
              class="notice-row"
              :class="{ active: selected && selected.id === t.id }"
              @click="selected = t"
            >
              <div class="row-content">
                <div style="display: flex; align-items: flex-start; justify-content: space-between; gap: 8px;">
                  <div class="row-title" style="flex: 1;">
                    {{ t.noticeTitle || `通知 #${t.noticeId}` }}
                  </div>
                  <span class="badge" :class="meta(t).cls">
                    {{ meta(t).text }}
                  </span>
                </div>

                <div class="row-meta" style="margin-top: 6px;">
                  <span class="meta-dept">已执行 {{ t.stepCnt ?? 0 }} 步</span>
                  <span>·</span>
                  <span class="meta-deadline">{{ (t.updatedAt || t.finishedAt || t.createdAt || '').replace('T', ' ').slice(0, 16) || '—' }}</span>
                </div>

                <div v-if="t.status === 'FAILED'" class="text-rose-400 text-xs mt-1" style="font-size: 11px;">
                  异常: {{ t.errorMsg || '任务未完成' }}
                </div>
              </div>
            </div>
          </div>

          <!-- 24px 渐变淡出遮罩 -->
          <div class="scroll-fade-mask"></div>
        </div>

        <!-- 人工手动重试操作区（左栏底部指定位置） -->
        <div class="master-action-toolbar" style="padding: 10px 14px; border-top: 1px solid var(--border-line); background: rgba(255, 255, 255, 0.02); display: flex; flex-direction: column; gap: 8px;">
          <div style="display: flex; align-items: center; justify-content: space-between; font-size: 11.5px; color: var(--text-muted);">
            <span>
              <span v-if="selected" style="color: var(--text-main); font-weight: 500;">
                已选任务 #{{ selected.id }}
              </span>
              <span v-else>未选中任务</span>
            </span>
            <span v-if="selected" class="badge sm" :class="meta(selected).cls">
              {{ meta(selected).text }}
            </span>
          </div>
          <button
            class="btn sm action-batch-btn"
            style="width: 100%; justify-content: center; display: flex; align-items: center; gap: 6px; border-color: rgba(190, 242, 100, 0.3); color: #bef264;"
            :disabled="!selected || retrying"
            @click="retry(selected)"
            title="清空当前任务轨迹并强制重新发起 Agent 研判"
          >
            <svg
              width="13"
              height="13"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              :class="{ 'animate-spin': retrying }"
            >
              <path d="M21.5 2v6h-6M21.34 15.57a10 10 0 1 1-.57-8.38l5.67-5.67"></path>
            </svg>
            <span>{{ retrying ? '正在重置投递…' : '人工强制重试此任务' }}</span>
          </button>
        </div>

        <!-- 底部概要计数条 -->
        <div class="master-foot" style="font-size: 11.5px; color: var(--text-faint);">
          <span>共 {{ filteredTasks.length }} 条任务记录</span>
          <span v-if="hasActive" class="text-lime-400">正在异步研判</span>
        </div>
      </aside>

      <!-- 右侧 Detail 详情阅读面板 (60%, #131417) -->
      <section class="detail-pane">
        <div v-if="selected" class="reading-container">
          <!-- 顶部面包屑与完整轨迹跳转链接 -->
          <div class="reading-nav">
            <div class="reading-breadcrumb">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <rect x="3" y="3" width="18" height="18" rx="2" ry="2"></rect>
                <line x1="3" y1="9" x2="21" y2="9"></line>
              </svg>
              <span>任务 #{{ selected.id }}</span>
              <span>/</span>
              <span style="color: var(--text-muted);">AI 研判结果明细</span>
            </div>

            <div style="display: flex; align-items: center; gap: 8px;">
              <button
                class="btn xs outline"
                :disabled="retrying"
                style="padding: 3px 8px; font-size: 11.5px; border-color: rgba(255, 255, 255, 0.15); color: var(--text-muted);"
                @click="retry(selected)"
                title="重新研判该任务"
              >
                ⟳ 重新研判
              </button>
              <RouterLink
                :to="`/tasks/${selected.id}/steps`"
                class="reading-ghost-link"
                style="display: flex; align-items: center; gap: 4px;"
              >
                <span>推理轨迹回放</span>
                <span>↗</span>
              </RouterLink>
            </div>
          </div>

          <!-- 标题与状态行 -->
          <h1 class="reading-title">{{ selected.noticeTitle || `通知 #${selected.noticeId}` }}</h1>

          <div class="reading-meta-line">
            <span class="badge" :class="meta(selected).cls">
              {{ meta(selected).text }}
            </span>
            <span>已执行 {{ selected.stepCnt ?? 0 }} 步推理</span>
            <span>·</span>
            <span>更新于 {{ (selected.updatedAt || selected.finishedAt || selected.createdAt || '').replace('T', ' ').slice(0, 16) || '—' }}</span>
          </div>

          <!-- WAITING_CONFIRM: 待补充确认交互框 -->
          <div v-if="selected.status === 'WAITING_CONFIRM'" class="confirm-box">
            <div class="confirm-head">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <circle cx="12" cy="12" r="10"></circle>
                <path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"></path>
                <line x1="12" y1="17" x2="12.01" y2="17"></line>
              </svg>
              <strong>大模型需要你补充确认：</strong>
            </div>
            <p class="confirm-question">
              {{ selected.confirmQuestion || '（后端未返回具体追问内容）' }}
            </p>
            <textarea
              v-model="answer"
              class="confirm-input"
              rows="4"
              placeholder="请输入补充说明（例如：是 / 否 / 具体护照有效期或参训意愿情况）"
            ></textarea>
            <div style="display: flex; justify-content: flex-end; margin-top: 10px;">
              <button
                class="btn accent-batch"
                :disabled="submitting || !answer.trim()"
                @click="submitAnswer"
              >
                {{ submitting ? '提交中…' : '提交回答并继续推理 ↵' }}
              </button>
            </div>
          </div>

          <!-- DONE: 结案研判结论卡片 -->
          <div v-else-if="selected.status === 'DONE' && selected.card" class="result-card">
            <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px;">
              <div style="display: flex; align-items: center; gap: 10px;">
                <span
                  class="verdict-pill"
                  :class="selected.card.applicable ? 'is-applicable' : 'is-not-applicable'"
                >
                  {{ selected.card.applicable ? '✓ 判定适用' : '✕ 判定不适用' }}
                </span>
                <span v-if="selected.card.deadline" class="text-xs text-zinc-400 font-mono">
                  截止 {{ selected.card.deadline }}
                </span>
              </div>
            </div>

            <!-- 日程冲突警示 -->
            <div v-if="selected.card.scheduleConflict" class="conflict-alert">
              ⚠ 经核验与你的个人课程/日程存在时间冲突，请留意协调安排
            </div>

            <!-- 研判理由 -->
            <div class="result-section">
              <div class="section-title">研判理由与判定结论</div>
              <p class="reading-body" style="font-size: 13.5px; line-height: 1.7;">
                {{ selected.card.reason || '无具体结论阐述' }}
              </p>
            </div>

            <!-- 需提交材料清单 -->
            <div v-if="selected.card.materials && selected.card.materials.length" class="result-section">
              <div class="section-title">需要提交的材料清单</div>
              <ul class="materials-list">
                <li v-for="(m, i) in selected.card.materials" :key="i">{{ m }}</li>
              </ul>
            </div>

            <!-- 原文依据 -->
            <div v-if="selected.card.evidenceQuotes && selected.card.evidenceQuotes.length" class="result-section">
              <div class="section-title">通知原文佐证依据</div>
              <blockquote
                v-for="(q, i) in selected.card.evidenceQuotes"
                :key="i"
                class="quote"
              >
                “{{ q }}”
              </blockquote>
            </div>
          </div>

          <!-- FAILED: 失败重试卡片 -->
          <div v-else-if="selected.status === 'FAILED'" class="failed-card">
            <div style="display: flex; align-items: center; gap: 8px; color: #f87171; font-weight: 600; font-size: 14px;">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <circle cx="12" cy="12" r="10"></circle>
                <line x1="15" y1="9" x2="9" y2="15"></line>
                <line x1="9" y1="9" x2="15" y2="15"></line>
              </svg>
              <span>推理流程中断（{{ selected.errorMsg || '未知异常' }}）</span>
            </div>
            <p class="text-xs text-zinc-400 mt-2">
              该任务在执行工具核验或大模型调用时触发熔断。点击下方按钮可重置任务状态并重新调度执行。
            </p>
            <div style="margin-top: 14px;">
              <button class="btn sm" style="border-color: rgba(244, 63, 94, 0.3); color: #fda4af;" @click="retry(selected)">
                立即重试该任务
              </button>
            </div>
          </div>

          <!-- RUNNING / PENDING: 进行中提示 -->
          <div v-else class="running-card">
            <div class="status-pulse-dot"></div>
            <div>
              <div class="font-medium text-white text-sm">AI Agent 正在进行多步推理核验</div>
              <div class="text-xs text-zinc-400 mt-1">系统将自动调用课程与日程工具核验门槛条件，完成后自动刷新…</div>
            </div>
          </div>
        </div>

        <!-- 未选中任务时的克制占位引导 (占满整屏，不再是悬浮小方块) -->
        <div v-else class="reading-empty">
          <div class="empty-icon-ring">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
              <rect x="2" y="3" width="20" height="14" rx="2" ry="2"></rect>
              <line x1="8" y1="21" x2="16" y2="21"></line>
              <line x1="12" y1="17" x2="12" y2="21"></line>
            </svg>
          </div>
          <span>选择左侧任一研判任务</span>
          <span class="empty-hint">查看 AI 推理链路条件核验明细、适用判定与原文佐证依据</span>
        </div>
      </section>
    </div>
  </div>
</template>
