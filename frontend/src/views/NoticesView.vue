<script setup>
import { computed, inject, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'

const router = useRouter()
const { userId, setUserId } = inject('session')

const users = ref([])
const notices = ref([])
const keyword = ref('')
const loading = ref(false)
const error = ref('')

const selectedIds = ref([])
const submitting = ref(false)
const singleSubmitting = ref(false)

const viewing = ref(null)
const detailLoading = ref(false)

const showForm = ref(false)
const saving = ref(false)
const syncing = ref(false)
const syncMsg = ref('')
const resetting = ref(false)

// 新增学生模态框状态
const showUserModal = ref(false)
const savingUser = ref(false)
const userModalError = ref('')
const userForm = reactive({
  userCode: '',
  name: '',
  enrollYear: 2024,
  college: '信息工程学院',
  major: '计算机科学与技术',
  gpa: '3.60',
  gpaRankPct: 10,
  isNeedy: false,
  cet4Score: 500,
  cet6Score: null
})

async function submitUserForm() {
  savingUser.value = true
  userModalError.value = ''
  try {
    const payload = {
      ...userForm,
      gpa: userForm.gpa ? parseFloat(userForm.gpa) : null
    }
    const newId = await api.createUser(payload)
    await loadUsers()
    setUserId(newId)
    showUserModal.value = false
    userForm.name = ''
    userForm.userCode = ''
  } catch (e) {
    userModalError.value = e.message || '创建学生失败'
  } finally {
    savingUser.value = false
  }
}
const form = reactive({
  title: '',
  dept: '',
  rawText: '',
  sourceUrl: '',
  publishedAt: '',
  deadline: ''
})

const searchInputRef = ref(null)

const currentUser = computed(() => users.value.find((u) => u.id === userId.value) || null)
const allChecked = computed(
  () => notices.value.length > 0 && selectedIds.value.length === notices.value.length
)

function formatTime(str) {
  if (!str) return '—'
  return str.replace('T', ' ').slice(0, 16)
}

// 截止日徽章分级：expired / urgent（7天内）/ neutral（无期限）/ 默认
function deadlineClass(deadline) {
  if (!deadline || deadline === '无期限') return 'is-neutral'
  const d = new Date(deadline)
  if (isNaN(d)) return ''
  const now = new Date()
  const diff = (d - now) / (1000 * 60 * 60 * 24)
  if (diff < 0) return 'is-expired'
  if (diff <= 7) return 'is-urgent'
  return ''
}

async function loadUsers() {
  try {
    const list = await api.listUsers()
    users.value = Array.isArray(list) ? list : []
    if (!userId.value && users.value.length) setUserId(users.value[0].id)
  } catch (e) {
    error.value = e.message
  }
}

async function loadNotices() {
  loading.value = true
  error.value = ''
  try {
    const list = await api.listNotices(keyword.value.trim() || undefined)
    notices.value = Array.isArray(list) ? list : []
    const ids = new Set(notices.value.map((n) => n.id))
    selectedIds.value = selectedIds.value.filter((id) => ids.has(id))

    // 默认高亮第一条通知阅读
    if (notices.value.length && (!viewing.value || !ids.has(viewing.value.id))) {
      openNotice(notices.value[0])
    }
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

let timer = null
watch(keyword, () => {
  clearTimeout(timer)
  timer = setTimeout(loadNotices, 300)
})

function toggle(id) {
  const i = selectedIds.value.indexOf(id)
  if (i >= 0) selectedIds.value.splice(i, 1)
  else selectedIds.value.push(id)
}

function toggleAll(e) {
  selectedIds.value = e.target.checked ? notices.value.map((n) => n.id) : []
}

async function openNotice(n) {
  if (n.rawText) {
    viewing.value = n
    return
  }
  detailLoading.value = true
  try {
    viewing.value = await api.getNotice(n.id)
  } catch (e) {
    error.value = e.message
  } finally {
    detailLoading.value = false
  }
}

async function submitBatch() {
  if (!userId.value) {
    error.value = '请先选择学生'
    return
  }
  if (!selectedIds.value.length) {
    error.value = '请至少勾选一条通知'
    return
  }
  submitting.value = true
  error.value = ''
  try {
    await api.createTasks(userId.value, selectedIds.value)
    router.push('/tasks')
  } catch (e) {
    error.value = e.message
  } finally {
    submitting.value = false
  }
}

// 智能单条/当前行研判入口（不用打勾也能研判）
async function submitSingleOrView() {
  if (!userId.value) {
    error.value = '请先选择学生'
    return
  }
  const targetId = selectedIds.value.length === 1 ? selectedIds.value[0] : (viewing.value ? viewing.value.id : null)
  if (!targetId) return
  submitting.value = true
  error.value = ''
  try {
    await api.createTasks(userId.value, [targetId])
    router.push('/tasks')
  } catch (e) {
    error.value = e.message
  } finally {
    submitting.value = false
  }
}

// 针对当前正在阅读的这一条快速发起研判
async function submitSingleNotice() {
  if (!userId.value) {
    error.value = '请先选择学生'
    return
  }
  if (!viewing.value) return
  singleSubmitting.value = true
  error.value = ''
  try {
    await api.createTasks(userId.value, [viewing.value.id])
    router.push('/tasks')
  } catch (e) {
    error.value = e.message
  } finally {
    singleSubmitting.value = false
  }
}

async function createNotice() {
  if (!form.title.trim() || !form.rawText.trim()) {
    error.value = '标题与正文不能为空'
    return
  }
  saving.value = true
  error.value = ''
  try {
    await api.createNotice({
      title: form.title.trim(),
      dept: form.dept.trim() || null,
      rawText: form.rawText,
      sourceUrl: form.sourceUrl.trim() || null,
      publishedAt: form.publishedAt || null,
      deadline: form.deadline || null
    })
    showForm.value = false
    Object.assign(form, { title: '', dept: '', rawText: '', sourceUrl: '', publishedAt: '', deadline: '' })
    await loadNotices()
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}

// 键盘 ⌘K / Ctrl+K 聚焦搜索框
function handleKeyDown(e) {
  if ((e.metaKey || e.ctrlKey) && e.key === 'k') {
    e.preventDefault()
    searchInputRef.value?.focus()
  }
}

// 从贺州学院等高校官网同步最新通知
async function handleSyncNotices() {
  syncing.value = true
  error.value = ''
  syncMsg.value = ''
  try {
    const count = await api.syncNotices('https://www.hzxy.edu.cn/xwzx/xxdt.htm', 10)
    await loadNotices()
    syncMsg.value = `同步成功！本次从高校官网抓取新增 ${count} 条通知`
    setTimeout(() => { syncMsg.value = '' }, 4000)
  } catch (e) {
    error.value = '抓取失败: ' + (e.message || '网络连接异常')
  } finally {
    syncing.value = false
  }
}

// 清理旧数据并重新生成 30 条高质量梯度通知
async function handleResetAll30() {
  if (!confirm('确定要清理全部旧数据并重新生成 30 条高质量梯度通知题目吗？此操作将同步重置评测集基准。')) return
  resetting.value = true
  error.value = ''
  syncMsg.value = ''
  try {
    const count = await api.resetAll30()
    selectedIds.value = []
    await loadUsers()
    await loadNotices()
    syncMsg.value = `数据已全部重置！成功生成 ${count} 篇全新梯度题目与评测真值！`
    setTimeout(() => { syncMsg.value = '' }, 5000)
  } catch (e) {
    error.value = '重置失败: ' + (e.message || '系统异常')
  } finally {
    resetting.value = false
  }
}

onMounted(() => {
  loadUsers()
  loadNotices()
  window.addEventListener('keydown', handleKeyDown)
})
</script>

<template>
  <div style="display: flex; flex-direction: column; height: 100%; overflow: hidden;">
    <!-- 顶部学生上下文条 (Glass Pills 半透明通透微光胶囊) -->
    <div class="student-strip">
      <span class="strip-label">学生视角:</span>
      <div style="display: flex; align-items: center; gap: 8px;">
        <select
          class="student-select"
          :value="userId ?? ''"
          @change="setUserId($event.target.value)"
        >
          <option v-if="!users.length" value="">加载中…</option>
          <option v-for="u in users" :key="u.id" :value="u.id">
            {{ u.name }} ({{ u.enrollYear || '' }}级 · {{ u.major || '' }})
          </option>
        </select>
        <button
          class="btn xs outline"
          style="padding: 4px 8px; font-size: 11.5px; border-color: rgba(255, 255, 255, 0.18);"
          title="录入新学生档案"
          @click="showUserModal = true"
        >
          + 新增学生
        </button>
      </div>

      <div v-if="currentUser" class="strip-tags">
        <!-- 通透酸绿微光胶囊 -->
        <span class="glass-pill highlight">
          GPA {{ currentUser.gpa ?? '—' }} (前{{ currentUser.gpaRankPct ?? '—' }}%)
        </span>
        <span class="glass-pill">{{ currentUser.isNeedy ? '困难生' : '非困难生' }}</span>
        <span class="glass-pill">CET-4 {{ currentUser.cet4Score ?? '未考' }}</span>
        <span class="glass-pill">{{ currentUser.college || '信息工程学院' }}</span>
      </div>
    </div>

    <!-- 错误与成功横幅提示 -->
    <div v-if="error" class="alert-box">{{ error }}</div>
    <div v-if="syncMsg" class="alert-box" style="border-color: rgba(190, 242, 100, 0.3); background: rgba(190, 242, 100, 0.08); color: #bef264;">
      ✓ {{ syncMsg }}
    </div>

    <!-- 左右分屏核心工作台 -->
    <div class="workbench">
      <!-- 左侧 Master 清单区 (42%, #0D0E10) -->
      <aside class="master-pane">
        <!-- 搜索与新增工具栏 (带搜索图标与 ⌘K 键盘微徽章) -->
        <div class="master-toolbar">
          <div class="search-wrap">
            <svg class="search-icon" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <circle cx="11" cy="11" r="8"></circle>
              <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
            </svg>
            <input
              ref="searchInputRef"
              v-model="keyword"
              class="search-input"
              placeholder="搜索通知标题…"
            />
            <span class="kbd-badge">⌘K</span>
          </div>
          <div style="display: flex; gap: 6px;">
            <button
              class="btn sm outline"
              :disabled="syncing"
              style="display: flex; align-items: center; gap: 4px; border-color: rgba(190, 242, 100, 0.3); color: #bef264;"
              @click="handleSyncNotices"
              title="从贺州学院官网增量抓取最新通知"
            >
              <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" :class="{ 'animate-spin': syncing }">
                <path d="M21.5 2v6h-6M21.34 15.57a10 10 0 1 1-.57-8.38l5.67-5.67"></path>
              </svg>
              <span>{{ syncing ? '抓取中…' : '抓取官网' }}</span>
            </button>
            <button class="btn sm outline" @click="showForm = true">+ 新增</button>
            <button
              class="btn sm outline"
              :disabled="resetting"
              style="display: flex; align-items: center; gap: 4px; border-color: rgba(244, 63, 94, 0.35); color: #fda4af;"
              @click="handleResetAll30"
              title="清空全部旧数据并重新生成30条高质量梯度通知"
            >
              <svg v-if="resetting" class="animate-spin" width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M21.5 2v6h-6M21.34 15.57a10 10 0 1 1-.57-8.38l5.67-5.67"></path>
              </svg>
              <span>{{ resetting ? '重置中…' : '重置30题' }}</span>
            </button>
          </div>
        </div>

        <!-- 列表滚动区容器 -->
        <div class="master-list-wrapper">
          <div class="master-list">
            <div v-if="loading" class="master-list">
              <!-- 骨架屏：加载时闪光条替代 "加载中…" -->
              <div v-for="i in 6" :key="i" class="skeleton-row">
                <div class="skeleton-line title" :style="{ width: (55 + i * 5) + '%' }"></div>
                <div class="skeleton-line meta" :style="{ width: (28 + i * 3) + '%' }"></div>
              </div>
            </div>
            <div v-else-if="!notices.length" class="empty" style="padding: 24px;">未找到匹配通知</div>

            <div
              v-for="n in notices"
              :key="n.id"
              class="notice-row"
              :class="{ active: viewing && viewing.id === n.id }"
              @click="openNotice(n)"
            >
              <!-- 自定义复选框: 镂空圆角方框，选中酸绿 -->
              <div class="custom-checkbox-wrap" @click.stop>
                <input
                  type="checkbox"
                  class="custom-checkbox"
                  :checked="selectedIds.includes(n.id)"
                  @change="toggle(n.id)"
                />
              </div>

              <!-- 双行结构: 标题 + 部门与截止日 -->
              <div class="row-content">
                <div class="row-title">{{ n.title }}</div>
                <div class="row-meta">
                  <span class="meta-dept">{{ n.dept || '未知部门' }}</span>
                  <span>·</span>
                  <span class="meta-deadline">截止 {{ n.deadline || '无期限' }}</span>
                </div>
              </div>
            </div>
          </div>

          <!-- 底部 24px 渐变淡出遮罩 (防止滚动到底部生硬腰斩) -->
          <div class="scroll-fade-mask"></div>
        </div>

        <!-- 底部吸底左右结构操作栏 -->
        <div class="master-foot">
          <label style="display: flex; align-items: center; gap: 8px; font-size: 12px; color: var(--text-muted); cursor: pointer;">
            <input
              type="checkbox"
              class="custom-checkbox"
              :checked="allChecked"
              @change="toggleAll"
            />
            全选 (已勾选 {{ selectedIds.length }}/{{ notices.length }})
          </label>

          <!-- 动态研判按钮：只选中1条时不带批量字样，勾选多条时为批量研判 -->
          <button
            class="btn action-batch-btn"
            :class="{ 'is-active': selectedIds.length > 0 || viewing }"
            :disabled="submitting || (!selectedIds.length && !viewing)"
            @click="selectedIds.length > 1 ? submitBatch() : submitSingleOrView()"
          >
            {{
              submitting
                ? '投递中…'
                : selectedIds.length > 1
                ? `批量发起研判 (${selectedIds.length})`
                : selectedIds.length === 1
                ? '发起研判'
                : viewing
                ? '发起研判'
                : '请选择通知'
            }}
          </button>
        </div>
      </aside>

      <!-- 右侧 Detail 正文阅读区 (58%, 纯暗色画布 #131417) -->
      <section class="detail-pane">
        <div v-if="viewing" class="reading-container">
          <!-- 顶部面包屑 (已移除右上角重复的外链按钮) -->
          <div class="reading-nav">
            <div class="reading-breadcrumb">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"></path>
              </svg>
              <span>{{ viewing.dept || '校内公文' }}</span>
              <span>/</span>
              <span style="color: var(--text-muted);">通知详情</span>
            </div>
          </div>

          <!-- 标题 -->
          <h1 class="reading-title">{{ viewing.title }}</h1>

          <!-- 紧凑元数据行 (带小图标，截止日带状态微光徽章) -->
          <div class="reading-meta-line">
            <!-- 部门图标 -->
            <div class="meta-item">
              <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <rect x="4" y="2" width="16" height="20" rx="2" ry="2"></rect>
                <path d="M9 22v-4h6v4"></path>
                <path d="M8 6h.01"></path>
                <path d="M16 6h.01"></path>
                <path d="M12 6h.01"></path>
                <path d="M12 10h.01"></path>
                <path d="M12 14h.01"></path>
                <path d="M16 10h.01"></path>
                <path d="M16 14h.01"></path>
                <path d="M8 10h.01"></path>
                <path d="M8 14h.01"></path>
              </svg>
              <span>{{ viewing.dept || '全校范围' }}</span>
            </div>

            <!-- 发布时间图标 -->
            <div class="meta-item">
              <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <circle cx="12" cy="12" r="10"></circle>
                <polyline points="12 6 12 12 16 14"></polyline>
              </svg>
              <span>{{ formatTime(viewing.publishedAt) }}</span>
            </div>

            <!-- 截止时间徽章 (有具体截止日为琥珀色，无期限为低饱和中性灰) -->
            <div class="deadline-badge" :class="deadlineClass(viewing.deadline)">
              <span class="status-dot"></span>
              <span>截止 {{ viewing.deadline || '无期限' }}</span>
            </div>
          </div>

          <!-- 正文主体 -->
          <div v-if="detailLoading" class="empty" style="padding: 30px 0;">正文读取中…</div>
          <article v-else class="reading-body">{{ viewing.rawText }}</article>

          <!-- 右侧阅读区底部平衡操作条 -->
          <footer class="reading-footer">
            <a
              v-if="viewing.sourceUrl"
              :href="viewing.sourceUrl"
              target="_blank"
              rel="noreferrer"
              class="btn sm"
            >
              查看原始公告链接 ↗
            </a>
            <span v-else class="text-faint text-xs">无外部链接</span>

            <button
              class="btn sm outline"
              :disabled="singleSubmitting"
              @click="submitSingleNotice"
            >
              {{ singleSubmitting ? '投递中…' : '仅针对此条发起研判 ↵' }}
            </button>
          </footer>
        </div>

        <div v-else class="reading-empty">
          <div class="empty-icon-ring">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
              <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
              <polyline points="14 2 14 8 20 8"></polyline>
              <line x1="16" y1="13" x2="8" y2="13"></line>
              <line x1="16" y1="17" x2="8" y2="17"></line>
            </svg>
          </div>
          <span>从左侧列表中选择通知</span>
          <span class="empty-hint">在此直接预览完整正文，或勾选后批量发起研判</span>
        </div>
      </section>
    </div>

    <!-- 新增通知弹窗 -->
    <div v-if="showForm" class="mask" @click.self="showForm = false">
      <div class="modal">
        <div class="modal-head">
          <span>录入新通知</span>
          <button class="btn sm" @click="showForm = false">✕</button>
        </div>
        <div class="modal-body">
          <div class="field">
            <label>通知标题 *</label>
            <input v-model="form.title" class="input" placeholder="例如：关于评选2026年度优秀志愿者的通知" />
          </div>
          <div class="row-2">
            <div class="field">
              <label>发布部门</label>
              <input v-model="form.dept" class="input" placeholder="如：校团委" />
            </div>
            <div class="field">
              <label>原文链接</label>
              <input v-model="form.sourceUrl" class="input" placeholder="https://" />
            </div>
          </div>
          <div class="row-2">
            <div class="field">
              <label>发布时间</label>
              <input v-model="form.publishedAt" type="datetime-local" class="input" />
            </div>
            <div class="field">
              <label>截止日期</label>
              <input v-model="form.deadline" type="date" class="input" />
            </div>
          </div>
          <div class="field">
            <label>通知正文 * (原样粘贴，保留原始换行)</label>
            <textarea v-model="form.rawText" class="textarea" rows="9"></textarea>
          </div>
        </div>
        <div class="modal-foot">
          <button class="btn" @click="showForm = false">取消</button>
          <button class="btn primary" :disabled="saving" @click="createNotice">
            {{ saving ? '保存中…' : '保存入库' }}
          </button>
        </div>
      </div>
    </div>

    <!-- 新增学生档案弹窗 -->
    <div v-if="showUserModal" class="mask" @click.self="showUserModal = false">
      <div class="modal" style="max-width: 540px;">
        <div class="modal-head">
          <span>录入新学生档案</span>
          <button class="btn sm" @click="showUserModal = false">✕</button>
        </div>
        <form class="modal-body" @submit.prevent="submitUserForm">
          <div class="row-2">
            <div class="field">
              <label>学生姓名 *</label>
              <input v-model="userForm.name" class="input" placeholder="例如：林晓" required />
            </div>
            <div class="field">
              <label>学号 (业务唯一标识) *</label>
              <input v-model="userForm.userCode" class="input" placeholder="例如：2024008" required />
            </div>
          </div>
          <div class="row-2">
            <div class="field">
              <label>所属学院 *</label>
              <input v-model="userForm.college" class="input" placeholder="例如：信息工程学院" required />
            </div>
            <div class="field">
              <label>专业名称 *</label>
              <input v-model="userForm.major" class="input" placeholder="例如：人工智能" required />
            </div>
          </div>
          <div class="row-3">
            <div class="field">
              <label>入学年份 *</label>
              <input v-model.number="userForm.enrollYear" type="number" class="input" placeholder="2024" required />
            </div>
            <div class="field">
              <label>GPA (满分5.0)</label>
              <input v-model="userForm.gpa" type="number" step="0.01" class="input" placeholder="3.60" />
            </div>
            <div class="field">
              <label>排名前 %</label>
              <input v-model.number="userForm.gpaRankPct" type="number" class="input" placeholder="10" />
            </div>
          </div>
          <div class="row-3">
            <div class="field">
              <label>四级成绩 (CET-4)</label>
              <input v-model.number="userForm.cet4Score" type="number" class="input" placeholder="520" />
            </div>
            <div class="field">
              <label>六级成绩 (CET-6)</label>
              <input v-model.number="userForm.cet6Score" type="number" class="input" placeholder="未考留空" />
            </div>
            <div class="field">
              <label>困难生认定</label>
              <select v-model="userForm.isNeedy" class="input" style="height: 38px;">
                <option :value="false">非困难生</option>
                <option :value="true">已认定困难生</option>
              </select>
            </div>
          </div>

          <div v-if="userModalError" class="alert-box" style="margin-top: 10px; color: #f87171; border-color: rgba(239, 68, 68, 0.3);">
            {{ userModalError }}
          </div>

          <div class="modal-foot" style="margin-top: 16px; padding-top: 12px; border-top: 1px solid var(--border-line);">
            <button type="button" class="btn" @click="showUserModal = false">取消</button>
            <button type="submit" class="btn primary" :disabled="savingUser">
              {{ savingUser ? '创建中…' : '保存档案' }}
            </button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>
