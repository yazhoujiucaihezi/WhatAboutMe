<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'

const router = useRouter()

const running = ref(false)
const report = ref(null)
const error = ref('')
const onlyWrong = ref(false)

async function run() {
  running.value = true
  error.value = ''
  try {
    report.value = await api.runEval()
  } catch (e) {
    error.value = e.message
  } finally {
    running.value = false
  }
}

const n = (v) => (typeof v === 'number' && Number.isFinite(v) ? v : 0)
const tp = computed(() => n(report.value?.tp))
const fp = computed(() => n(report.value?.fp))
const fn = computed(() => n(report.value?.fn))
const tn = computed(() => n(report.value?.tn))

const judged = computed(() => tp.value + fp.value + fn.value + tn.value)
const ratio = (a, b) => (b > 0 ? a / b : null)

// 后端可能给 0~1 的比率，也可能已经乘过 100，这里都兜住
const pct = (v) => {
  if (v === null || v === undefined || Number.isNaN(Number(v))) return '—'
  const x = Number(v)
  return `${(x > 1.5 ? x : x * 100).toFixed(1)}%`
}

const accuracy = computed(
  () => report.value?.accuracy ?? ratio(tp.value + tn.value, judged.value)
)
const fnRate = computed(
  () => report.value?.falseNegativeRate ?? ratio(fn.value, fn.value + tp.value)
)
const fpRate = computed(
  () => report.value?.falsePositiveRate ?? ratio(fp.value, fp.value + tn.value)
)
const deadlineAcc = computed(() => report.value?.deadlineAccuracy ?? null)
const quotePass = computed(() => report.value?.quotePassRate ?? null)
const askRate = computed(
  () => report.value?.askRate ?? report.value?.waitingConfirmRate ?? null
)
const avgSteps = computed(() => report.value?.avgSteps ?? null)
const avgCost = computed(
  () => report.value?.avgDurationMs ?? report.value?.avgCostMs ?? report.value?.avgLatencyMs ?? null
)

const samples = computed(() => {
  const list = Array.isArray(report.value?.samples) ? report.value.samples : []
  return onlyWrong.value
    ? list.filter((s) => s.applicableCorrect === false || s.deadlineCorrect === false || s.quotePassed === false || s.status === 'FAILED')
    : list
})

const wrongCount = computed(() => {
  const list = Array.isArray(report.value?.samples) ? report.value.samples : []
  return list.filter((s) => s.applicableCorrect === false || s.deadlineCorrect === false || s.quotePassed === false || s.status === 'FAILED').length
})

function wrongType(s) {
  if (s.actualApplicable === null || s.actualApplicable === undefined) {
    if (s.status === 'FAILED') return s.errorMsg || '异常'
    if (s.status === 'WAITING_CONFIRM') return '待确认'
    return '未完成'
  }
  if (s.applicableCorrect === false) {
    return s.expectedApplicable ? '漏报 FN' : '误报 FP'
  }
  if (s.deadlineCorrect === false) return '日期错'
  if (s.quotePassed === false) return '引用未过'
  return ''
}

function openSteps(s) {
  if (s.taskId) router.push(`/tasks/${s.taskId}/steps`)
}
</script>

<template>
  <div class="eval-workbench-view">
    <!-- 顶部状态栏与操作栏 -->
    <div class="student-strip">
      <div style="display: flex; align-items: center; gap: 8px;">
        <span class="strip-label" style="font-weight: 600; color: var(--text-main);">离线评测基准</span>
        <span class="glass-pill">端到端全量样本核验</span>
      </div>

      <!-- 右侧核心运行按钮 (高对比度荧光酸绿) -->
      <div style="margin-left: auto; display: flex; align-items: center; gap: 12px;">
        <span v-if="running" class="glass-pill highlight" style="font-size: 11.5px;">
          <span class="status-pulse-dot"></span>
          评测推理执行中…
        </span>

        <button
          class="btn action-batch-btn is-active"
          :disabled="running"
          @click="run"
        >
          <svg v-if="!running" width="13" height="13" viewBox="0 0 24 24" fill="currentColor">
            <polygon points="5 3 19 12 5 21 5 3"></polygon>
          </svg>
          <svg v-else class="animate-spin" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M21.5 2v6h-6M21.34 15.57a10 10 0 1 1-.57-8.38l5.67-5.67"></path>
          </svg>
          <span>{{ running ? '评测执行中（调用真实模型约需数分钟）…' : '▶ 运行全量离线评测' }}</span>
        </button>
      </div>
    </div>

    <!-- 异常横幅 -->
    <div v-if="error" class="error-banner">
      <div style="display: flex; align-items: center; gap: 8px;">
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="12" cy="12" r="10"></circle>
          <line x1="12" y1="8" x2="12" y2="12"></line>
          <line x1="12" y1="16" x2="12.01" y2="16"></line>
        </svg>
        <span>{{ error }}</span>
      </div>
      <button class="btn sm outline" style="border-color: rgba(244, 63, 94, 0.3); color: #fda4af;" @click="run">
        重新发起评测
      </button>
    </div>

    <!-- 滚动主体区 -->
    <div class="eval-content-scroll">
      <div class="eval-container">
        <!-- 顶部 4 列常驻核心指标看板骨架 (未运行时显示 --，保证页面不跳动) -->
        <div class="metric-grid-4">
          <!-- 1. 总体准确率 -->
          <div class="eval-stat-card">
            <div class="stat-head">
              <span class="stat-lbl">总体判定准确率</span>
              <span class="stat-tag">ACCURACY</span>
            </div>
            <div class="stat-num" :class="{ 'is-empty': !report }">
              {{ report ? pct(accuracy) : '—' }}
            </div>
            <div class="stat-sub">
              <span>(TP + TN) / 总样本判定量</span>
            </div>
          </div>

          <!-- 2. 漏报率 (FN，核心指标) -->
          <div class="eval-stat-card" :class="{ 'is-alert': report && fn > 0 }">
            <div class="stat-head">
              <span class="stat-lbl">漏报率 (FN Rate · 优先优化)</span>
              <span class="stat-tag alert">MISSING</span>
            </div>
            <div class="stat-num" :class="{ 'is-empty': !report, 'text-rose-400': report && fn > 0 }">
              {{ report ? pct(fnRate) : '—' }}
            </div>
            <div class="stat-sub">
              <span>应通知却被判定为不适用</span>
            </div>
          </div>

          <!-- 3. 误报率 (FP) -->
          <div class="eval-stat-card">
            <div class="stat-head">
              <span class="stat-lbl">误报率 (FP Rate)</span>
              <span class="stat-tag">FALSE POS</span>
            </div>
            <div class="stat-num" :class="{ 'is-empty': !report }">
              {{ report ? pct(fpRate) : '—' }}
            </div>
            <div class="stat-sub">
              <span>不适用却被错误推送给学生</span>
            </div>
          </div>

          <!-- 4. 原文佐证通过率 -->
          <div class="eval-stat-card">
            <div class="stat-head">
              <span class="stat-lbl">原文佐证引用率</span>
              <span class="stat-tag">QUOTES</span>
            </div>
            <div class="stat-num" :class="{ 'is-empty': !report }">
              {{ report ? pct(quotePass) : '—' }}
            </div>
            <div class="stat-sub">
              <span>判定结果包含有效原文引用条款</span>
            </div>
          </div>
        </div>

        <!-- 次级分项指标小胶囊条 (评测完成后展示) -->
        <div v-if="report" class="secondary-metric-strip">
          <div class="sec-item">
            <span class="sec-lbl">截止时间准确率:</span>
            <span class="sec-val">{{ pct(deadlineAcc) }}</span>
          </div>
          <div class="sec-divider">·</div>
          <div class="sec-item">
            <span class="sec-lbl">挂起追问触发率:</span>
            <span class="sec-val">{{ pct(askRate) }}</span>
          </div>
          <div class="sec-divider">·</div>
          <div class="sec-item">
            <span class="sec-lbl">平均推理步数:</span>
            <span class="sec-val">{{ avgSteps != null ? Number(avgSteps).toFixed(1) : '—' }} 步</span>
          </div>
          <div class="sec-divider">·</div>
          <div class="sec-item">
            <span class="sec-lbl">平均响应耗时:</span>
            <span class="sec-val">{{ avgCost != null ? `${Math.round(Number(avgCost) / 1000)}s` : '—' }}</span>
          </div>
        </div>

        <!-- 未评测状态：大画布中央精致空状态引导 -->
        <div v-if="!report" class="eval-empty-card">
          <div class="empty-icon-wrap">
            <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
              <circle cx="12" cy="12" r="10"></circle>
              <path d="M12 6v6l4 2"></path>
              <line x1="8" y1="2" x2="16" y2="2"></line>
            </svg>
          </div>
          <div class="empty-title">尚未生成离线评测基准</div>
          <p class="empty-desc">
            系统内置了覆盖奖学金、缓考、体测、重修等高频场景的评测基准样本。<br />
            点击右上角按钮开始端到端全量核验，计算混淆矩阵、漏报率与原文佐证质量。
          </p>
          <div class="empty-actions">
            <button
              class="btn action-batch-btn is-active"
              :disabled="running"
              @click="run"
            >
              ▶ 立即运行全量评测
            </button>
          </div>
        </div>

        <!-- 评测完成状态：两列仪表盘布局 (混淆矩阵 + 样本明细) -->
        <div v-else class="eval-dashboard-grid">
          <!-- 左列：混淆矩阵 (Confusion Matrix) -->
          <div class="dashboard-panel matrix-panel">
            <div class="panel-header">
              <div style="display: flex; align-items: center; gap: 8px;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <rect x="3" y="3" width="18" height="18" rx="2" ry="2"></rect>
                  <line x1="3" y1="9" x2="21" y2="9"></line>
                  <line x1="9" y1="21" x2="9" y2="9"></line>
                </svg>
                <span class="panel-title">混淆矩阵 (Confusion Matrix)</span>
              </div>
              <span class="panel-meta">判定 {{ judged }} 条 · 异常 {{ n(report.failed ?? report.incomplete) }}</span>
            </div>

            <div class="panel-body">
              <div class="matrix-table-wrap">
                <table class="matrix-refined">
                  <thead>
                    <tr>
                      <th class="matrix-corner"></th>
                      <th class="matrix-col-head">模型判为适用</th>
                      <th class="matrix-col-head">模型判为不适用</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <th class="matrix-row-head">真实标注适用</th>
                      <td class="cell-tp">
                        <span class="cell-val">{{ tp }}</span>
                        <span class="cell-sub">TP 正确放行</span>
                      </td>
                      <td class="cell-fn">
                        <span class="cell-val">{{ fn }}</span>
                        <span class="cell-sub">FN 漏报 (需优先优化)</span>
                      </td>
                    </tr>
                    <tr>
                      <th class="matrix-row-head">真实标注不适用</th>
                      <td class="cell-fp">
                        <span class="cell-val">{{ fp }}</span>
                        <span class="cell-sub">FP 误报 (误扰学生)</span>
                      </td>
                      <td class="cell-tn">
                        <span class="cell-val">{{ tn }}</span>
                        <span class="cell-sub">TN 正确拦截</span>
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>

              <!-- 矩阵指标图例说明 -->
              <div class="matrix-legend">
                <div class="legend-row">
                  <span class="dot-good"></span>
                  <span>绿色格子 (TP/TN): 符合预期，判定结论与专家标注完全一致</span>
                </div>
                <div class="legend-row">
                  <span class="dot-bad"></span>
                  <span>红色/警示格子 (FN/FP): 模型研判失误，建议重点查看错题轨迹</span>
                </div>
              </div>
            </div>
          </div>

          <!-- 右列：样本明细列表 (可筛选仅看错题) -->
          <div class="dashboard-panel samples-panel">
            <div class="panel-header">
              <div style="display: flex; align-items: center; gap: 8px;">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                  <polyline points="14 2 14 8 20 8"></polyline>
                  <line x1="16" y1="13" x2="8" y2="13"></line>
                  <line x1="16" y1="17" x2="8" y2="17"></line>
                  <polyline points="10 9 9 9 8 9"></polyline>
                </svg>
                <span class="panel-title">评测样本核验明细 ({{ samples.length }})</span>
              </div>

              <!-- 精致仅看错题勾选框 -->
              <label class="only-wrong-switch">
                <input v-model="onlyWrong" type="checkbox" class="custom-checkbox" />
                <span :class="{ 'text-rose-400 font-medium': onlyWrong && wrongCount > 0 }">
                  仅看错题 ({{ wrongCount }})
                </span>
              </label>
            </div>

            <div class="panel-body tight">
              <div v-if="!samples.length" class="empty" style="padding: 36px 0;">
                {{ onlyWrong ? '太棒了，当前评测中未发现错题！' : '没有符合条件的样本数据' }}
              </div>

              <div v-else class="samples-table-wrap">
                <table class="table-refined">
                  <thead>
                    <tr>
                      <th>通知标题</th>
                      <th style="width: 80px; text-align: center;">预期</th>
                      <th style="width: 80px; text-align: center;">实际判定</th>
                      <th style="width: 100px;">核验结果</th>
                      <th style="width: 60px; text-align: right;">步数</th>
                      <th style="width: 50px; text-align: center;">轨迹</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr
                      v-for="(s, i) in samples"
                      :key="s.caseId ?? i"
                      :class="{ 'row-error': !s.applicableCorrect || s.status === 'FAILED' }"
                      @click="openSteps(s)"
                    >
                      <td class="cell-title">
                        <span class="sample-title-text" :title="s.noticeTitle || `通知 #${s.noticeId}`">
                          {{ s.noticeTitle || `通知 #${s.noticeId}` }}
                        </span>
                      </td>
                      <td style="text-align: center;">
                        <span class="mini-tag" :class="s.expectedApplicable ? 'is-green' : 'is-gray'">
                          {{ s.expectedApplicable ? '适用' : '不适用' }}
                        </span>
                      </td>
                      <td style="text-align: center;">
                        <span
                          v-if="s.actualApplicable === null || s.actualApplicable === undefined"
                          class="mini-tag is-pending"
                        >
                          未完成
                        </span>
                        <span
                          v-else
                          class="mini-tag"
                          :class="s.actualApplicable ? 'is-green' : 'is-gray'"
                        >
                          {{ s.actualApplicable ? '适用' : '不适用' }}
                        </span>
                      </td>
                      <td>
                        <span
                          v-if="wrongType(s)"
                          class="error-flag"
                        >
                          {{ wrongType(s) }}
                        </span>
                        <span v-else class="text-xs text-lime-400 font-mono">
                          ✓ 完全吻合
                        </span>
                      </td>
                      <td style="text-align: right; font-family: ui-monospace, monospace; color: var(--text-muted); font-size: 11.5px;">
                        {{ s.steps ?? '—' }}
                      </td>
                      <td style="text-align: center;">
                        <span class="ghost-link-arrow">↗</span>
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
