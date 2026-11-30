<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api, PHASE_META } from '../api'

const route = useRoute()
const taskId = computed(() => route.params.taskId)

const steps = ref([])
const loading = ref(false)
const error = ref('')
const openSeq = ref([])

const meta = (p) => PHASE_META[p] || { text: p || '—', cls: '' }
const TAG = { HARD: 'hard', SOFT: 'soft', MISSING: 'missing' }

function isOpen(seq) {
  return openSeq.value.includes(seq)
}

function toggle(seq) {
  const i = openSeq.value.indexOf(seq)
  if (i >= 0) openSeq.value.splice(i, 1)
  else openSeq.value.push(seq)
}

function pretty(raw) {
  if (!raw) return ''
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch (e) {
    return raw
  }
}

// PLAN 阶段的条件清单可能落在 toolArgs / argsJson 或 toolObservation 里，都兼容
function conditionsOf(step) {
  for (const raw of [step.toolArgs, step.argsJson, step.toolObservation]) {
    if (!raw) continue
    try {
      const o = JSON.parse(raw)
      if (o && Array.isArray(o.conditions) && o.conditions.length) return o.conditions
    } catch (e) {
      // 不是 JSON，跳过
    }
  }
  return []
}

function short(text, limit = 260) {
  if (!text) return ''
  return text.length > limit ? text.slice(0, limit) + '…' : text
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const list = await api.getSteps(taskId.value)
    steps.value = (Array.isArray(list) ? list : []).sort((a, b) => (a.seq ?? 0) - (b.seq ?? 0))
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="eval-workbench-view">
    <!-- 顶部状态栏与导航 -->
    <div class="student-strip">
      <div style="display: flex; align-items: center; gap: 8px;">
        <RouterLink to="/tasks" class="btn sm outline" style="padding: 3px 8px; font-size: 12px;">
          ← 返回工作台
        </RouterLink>
        <span class="strip-label" style="font-weight: 600; color: var(--text-main);">推理轨迹回放</span>
        <span class="glass-pill">任务 #{{ taskId }}</span>
      </div>

      <div style="margin-left: auto; display: flex; align-items: center; gap: 10px;">
        <span class="text-xs text-zinc-500 font-mono">共 {{ steps.length }} 个推理阶段</span>
        <button class="btn sm outline" :disabled="loading" @click="load">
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
          <span>{{ loading ? '拉取中…' : '刷新轨迹' }}</span>
        </button>
      </div>
    </div>

    <!-- 异常横幅 -->
    <div v-if="error" class="error-banner">
      <span>{{ error }}</span>
      <button class="btn sm outline" @click="load">重试</button>
    </div>

    <!-- 轨迹时间轴主体容器 -->
    <div class="eval-content-scroll">
      <div class="eval-container" style="max-width: 860px;">
        <div class="dashboard-panel">
          <div class="panel-header">
            <span class="panel-title">Agent 多步推理与工具调用时序图</span>
            <span class="panel-meta">按 seq 升序排列</span>
          </div>

          <div class="panel-body">
            <div v-if="loading && !steps.length" class="empty" style="padding: 40px 0;">
              轨迹数据加载中…
            </div>
            <div v-else-if="!steps.length" class="empty" style="padding: 40px 0;">
              该任务尚未记录执行轨迹
            </div>

            <ol v-else class="timeline">
              <li v-for="s in steps" :key="s.seq" class="step" :class="meta(s.phase).cls">
                <div class="step-head">
                  <span class="seq">#{{ s.seq }}</span>
                  <span class="phase" :class="meta(s.phase).cls">{{ meta(s.phase).text }}</span>
                  <span v-if="s.toolName" class="tool-name">{{ s.toolName }}</span>
                  <span class="spacer"></span>
                  <span v-if="s.latencyMs != null" class="text-xs text-zinc-500 font-mono">{{ s.latencyMs }} ms</span>
                </div>

                <p v-if="s.thought" class="thought">{{ s.thought }}</p>

                <!-- PLAN：条件清单 -->
                <ul v-if="conditionsOf(s).length" class="cond-list">
                  <li v-for="(c, i) in conditionsOf(s)" :key="i" class="cond">
                    <span class="tag" :class="TAG[c.type] || 'missing'">{{ c.type || '—' }}</span>
                    <div>
                      <div style="font-weight: 500;">{{ c.text }}</div>
                      <div v-if="c.quote" class="text-xs text-zinc-400 mt-1">原文佐证：“{{ c.quote }}”</div>
                    </div>
                  </li>
                </ul>

                <!-- REJECT：打回原因 -->
                <div v-if="s.phase === 'REJECT'" class="failed-card" style="margin-top: 10px; padding: 12px 14px;">
                  {{ s.rejectReason || s.toolObservation || '引用校验未通过' }}
                </div>

                <!-- TOOL_CALL / 其他：入参与观察 -->
                <template v-else>
                  <div v-if="s.toolArgs || s.argsJson" style="margin-top: 10px;">
                    <button class="toggle" @click="toggle(s.seq)">
                      {{ isOpen(s.seq) ? '收起入参' : '展开入参 ▾' }}
                    </button>
                    <div v-if="isOpen(s.seq)" class="code mt8">{{ pretty(s.toolArgs || s.argsJson) }}</div>
                  </div>

                  <div v-if="s.toolObservation" style="margin-top: 10px;">
                    <div class="text-xs text-zinc-500 mb-1 font-mono">EXECUTION OBSERVATION</div>
                    <div class="code">
                      {{ isOpen(s.seq) ? s.toolObservation : short(s.toolObservation) }}
                    </div>
                    <button
                      v-if="s.toolObservation && s.toolObservation.length > 260"
                      class="toggle"
                      style="margin-top: 6px;"
                      @click="toggle(s.seq)"
                    >
                      {{ isOpen(s.seq) ? '收起完整返回' : '展开完整返回 ▾' }}
                    </button>
                  </div>
                </template>
              </li>
            </ol>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
