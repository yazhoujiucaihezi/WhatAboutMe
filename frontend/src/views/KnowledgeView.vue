<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api'

const SAMPLE_DOC_NAME = '2026本科生奖学金评定细则.md'
const SAMPLE_DOC_CONTENT = `# 2026 年本科生奖学金评定细则（修订版）

## 第一章 奖学金类别与资助标准
1. 国家奖学金：奖励标准为 8000 元/人/学年，不可与国家励志奖学金兼得。
2. 国家励志奖学金：奖励标准为 5000 元/人/学年，仅限学校当年认定的家庭经济困难学生参评。
3. 校级一等奖学金：奖励标准为 3000 元/人/学年，名额不超过各专业参评人数的 5%。
4. 校级二等奖学金：奖励标准为 1500 元/人/学年，名额不超过各专业参评人数的 10%。
5. 校级三等奖学金：奖励标准为 800 元/人/学年，名额不超过各专业参评人数的 15%。
6. 单项突破奖学金（科研创新奖、学科竞赛奖、社会实践奖）：奖励标准为 1000 元/人/学年，仅可与校级三等奖学金兼得，不可与校级一、二等奖学金及国家奖学金兼得。

## 第二章 参评硬性条件与成绩要求
### 2.1 国家奖学金硬性门槛
- 本学年学业成绩排名与综合素质测评排名均须位于本专业前 10%；
- 本学年所有必修课、专业限选课无任何不及格（挂科）或缓考未通过记录；
- 若学业成绩排名在前 10% 至 30% 之间，但在国家级 A 类学科竞赛中获得一等奖及以上（排名前二）或在核心期刊以第一作者发表学术论文，经学院学术委员会联名推荐，可破格参评。

### 2.2 国家励志奖学金硬性门槛
- 须已通过本学年家庭经济困难认定（特别困难、困难、一般困难均可）；
- 本学年学业成绩排名位于本专业前 30%，综合测评排名位于前 35%；
- 关于挂科的特殊说明：本学年内须无任何挂科记录；若学生在大一学年曾有挂科，但已通过补考或重修取得及格成绩，且大二本学年无新增挂科记录，仍具备国家励志奖学金参评资格。

### 2.3 校级奖学金硬性门槛
- 校级一等奖学金要求本学年无挂科，且体测成绩达到 75 分及以上（因病免测需附二甲及以上医院证明）；
- 校级二、三等奖学金要求本学年必修课无挂科，选修课挂科不超过 1 门且已重修通过。

## 第三章 综合素质测评与加分项
综合素质测评总分（100 分制）= 学业成绩分 × 70% + 德育表现分 × 15% + 创新实践加分 × 15%。
- 计算机、软件、物联网工程专业学生通过国家软考中级加 3.0 分，通过软考高级加 5.0 分；
- 通过大学英语四级（CET-4 ≥ 425 分）加 1.0 分，通过六级（CET-6 ≥ 425 分）加 2.0 分（当年有效，不重复加分）；
- 国家级 A 类竞赛（如蓝桥杯国赛、中国国际大学生创新大赛、全国电赛、ACM-ICPC）一等奖加 6.0 分、二等奖加 4.5 分、三等奖加 3.0 分。

## 第四章 一票否决与申诉渠道
1. 本学年受到警告及以上纪律处分、考试作弊或无故旷课累计 12 学时及以上者，取消本学年所有奖学金参评资格；
2. 纸质证明提交地点：学院学工办（实验楼 B304，联系人：李老师，办公电话：0774-5228899），申诉邮箱：xuegong@example.edu.cn。`

const stats = ref({ docCount: 0, chunkCount: 0, docs: [] })
const statsLoading = ref(false)
const statsError = ref('')

const docName = ref('')
const docContent = ref('')
const ingesting = ref(false)
const ingestMsg = ref('')
const ingestErr = ref('')

const query = ref('')
const topK = ref(3)
const searching = ref(false)
const searchErr = ref('')
const hits = ref([])
const hasSearched = ref(false)

const quickQueries = [
  '大一挂过科补考过了，大二没挂科，还能评国家励志奖学金吗？',
  '实验楼 B304 联系人是谁，办公电话多少？',
  '校级一等奖学金和单项突破奖学金能兼得吗？'
]

async function loadStats() {
  statsLoading.value = true
  statsError.value = ''
  try {
    const data = await api.getKnowledgeStats()
    if (data && typeof data === 'object') {
      stats.value = {
        docCount: data.docCount ?? 0,
        chunkCount: data.chunkCount ?? 0,
        docs: Array.isArray(data.docs) ? data.docs : []
      }
    }
  } catch (e) {
    statsError.value = e.message || '获取知识库状态失败'
  } finally {
    statsLoading.value = false
  }
}

function fillSample() {
  docName.value = SAMPLE_DOC_NAME
  docContent.value = SAMPLE_DOC_CONTENT
  ingestMsg.value = ''
  ingestErr.value = ''
}

function clearForm() {
  docName.value = ''
  docContent.value = ''
  ingestMsg.value = ''
  ingestErr.value = ''
}

async function handleIngest() {
  const name = docName.value.trim()
  const content = docContent.value.trim()
  if (!name || !content) {
    ingestErr.value = '请先填写校规文档名称和正文内容'
    return
  }
  ingesting.value = true
  ingestMsg.value = ''
  ingestErr.value = ''
  try {
    const res = await api.ingestKnowledge(name, content)
    const count = res?.chunkCount ?? 0
    ingestMsg.value = `入库成功：「${res?.docName || name}」共切分并向量化 ${count} 个切片（已落盘）`
    await loadStats()
  } catch (e) {
    ingestErr.value = e.message || '文档入库失败'
  } finally {
    ingesting.value = false
  }
}

async function handleSearch(qOverride) {
  if (typeof qOverride === 'string') query.value = qOverride
  const q = query.value.trim()
  if (!q) {
    searchErr.value = '请输入要检索的校规关键词或问题'
    return
  }
  searching.value = true
  searchErr.value = ''
  hasSearched.value = true
  try {
    const list = await api.searchKnowledge(q, topK.value)
    hits.value = Array.isArray(list) ? list : []
  } catch (e) {
    searchErr.value = e.message || '混合检索失败'
    hits.value = []
  } finally {
    searching.value = false
  }
}

onMounted(loadStats)
</script>

<template>
  <div class="kb-view">
    <!-- 顶部状态条 -->
    <div class="student-strip">
      <div class="kb-strip-left">
        <span class="strip-label" style="font-weight: 600; color: var(--text-main);">校规知识库</span>
        <span class="glass-pill highlight">Agentic RAG · RRF 混合检索</span>
        <span class="glass-pill">
          已入库 {{ stats.docCount }} 份文档 · {{ stats.chunkCount }} 个切片
        </span>
      </div>

      <div class="kb-strip-right">
        <button class="btn sm outline" @click="fillSample">一键填入《奖学金细则》示例</button>
        <button class="btn sm outline" :disabled="statsLoading" @click="loadStats">
          {{ statsLoading ? '刷新中…' : '刷新索引状态' }}
        </button>
      </div>
    </div>

    <div v-if="statsError" class="error-banner">
      <span>{{ statsError }}（提示：后端 KnowledgeController 启动后即可联动）</span>
    </div>

    <!-- 主体左右分栏 -->
    <div class="kb-split">
      <!-- 左栏：入库与已入库文档 -->
      <section class="kb-pane kb-pane-left">
        <div class="kb-pane-head">
          <div>
            <h2 class="kb-title">1. 校规文档入库</h2>
            <p class="kb-sub">切片（300字/重叠50字）→ Gemini Embedding 向量化 → 本地 JSON 索引，供 Agent 自主调用 search_policy</p>
          </div>
        </div>

        <!-- 已入库文档标签栏 -->
        <div v-if="stats.docs.length" class="kb-doc-chips">
          <span v-for="d in stats.docs" :key="d.docName" class="kb-doc-chip">
            <span class="kb-dot"></span>
            <span>{{ d.docName }}</span>
            <span class="kb-chip-count">{{ d.chunkCount }} 块</span>
          </span>
        </div>
        <div v-else class="kb-empty-hint">
          当前索引为空，点击右上角「一键填入《奖学金细则》示例」即可快速体验入库。
        </div>

        <div class="kb-field">
          <label class="kb-label">文档名称（同名文档将自动覆盖去重）</label>
          <input
            v-model="docName"
            type="text"
            class="kb-input"
            placeholder="例如：2026本科生奖学金评定细则.md"
          />
        </div>

        <div class="kb-field kb-field-grow">
          <div class="kb-label-row">
            <label class="kb-label">校规/长文档正文</label>
            <span class="kb-char-count">{{ docContent.length }} 字</span>
          </div>
          <textarea
            v-model="docContent"
            class="kb-textarea"
            placeholder="粘贴《学生手册》《奖学金评定细则》《转专业管理办法》等长文本条款…"
          ></textarea>
        </div>

        <div v-if="ingestMsg" class="kb-alert is-ok">{{ ingestMsg }}</div>
        <div v-if="ingestErr" class="kb-alert is-err">{{ ingestErr }}</div>

        <div class="kb-actions">
          <button
            class="btn action-batch-btn is-active"
            :disabled="ingesting"
            @click="handleIngest"
          >
            {{ ingesting ? '正在切片并调用 Embedding 向量化…' : '切片向量化并入库' }}
          </button>
          <button class="btn sm outline" :disabled="ingesting" @click="clearForm">清空</button>
        </div>
      </section>

      <!-- 右栏：混合检索调试台 -->
      <section class="kb-pane kb-pane-right">
        <div class="kb-pane-head">
          <div>
            <h2 class="kb-title">2. 混合检索调试台（Vector + Keyword + RRF）</h2>
            <p class="kb-sub">与 Agent 后台调用的 search_policy 工具走同一套混合检索内核，可实时核验召回原文与 RRF 得分</p>
          </div>
        </div>

        <div class="kb-search-bar">
          <input
            v-model="query"
            type="text"
            class="kb-input kb-search-input"
            placeholder="输入校规问题或精确关键词（如 B304、励志奖学金挂科）…"
            @keyup.enter="handleSearch()"
          />
          <select v-model.number="topK" class="kb-select" title="返回 Top-K 切片数">
            <option :value="3">Top 3</option>
            <option :value="4">Top 4</option>
            <option :value="6">Top 6</option>
          </select>
          <button
            class="btn action-batch-btn is-active"
            :disabled="searching"
            @click="handleSearch()"
          >
            {{ searching ? '检索中…' : '混合检索' }}
          </button>
        </div>

        <div class="kb-quick-row">
          <span class="kb-quick-label">快捷测试：</span>
          <button
            v-for="q in quickQueries"
            :key="q"
            class="kb-quick-btn"
            :disabled="searching"
            @click="handleSearch(q)"
          >
            {{ q }}
          </button>
        </div>

        <div v-if="searchErr" class="kb-alert is-err">{{ searchErr }}</div>

        <div class="kb-results">
          <div v-if="searching" class="kb-placeholder">
            正在执行双路召回（余弦向量 + 2-gram TF-IDF）与 RRF 融合排序…
          </div>
          <div v-else-if="!hasSearched" class="kb-placeholder">
            入库校规后，在上方输入问题或点一个快捷测试，查看混合检索命中的 Top-K 原文切片。
          </div>
          <div v-else-if="!hits.length" class="kb-placeholder">
            未命中任何相关切片，请确认已入库校规文档或换个关键词试试。
          </div>
          <div v-else class="kb-hit-list">
            <article v-for="(item, idx) in hits" :key="idx" class="kb-hit-card">
              <div class="kb-hit-meta">
                <div class="kb-hit-source">
                  <span class="kb-hit-rank">[{{ idx + 1 }}]</span>
                  <span>{{ item.docName || '未知文档' }}</span>
                </div>
                <span class="kb-hit-score">
                  RRF {{ Number(item.score ?? 0).toFixed(4) }}
                </span>
              </div>
              <pre class="kb-hit-content">{{ item.content }}</pre>
            </article>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.kb-view {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  background: var(--bg-left);
}

.kb-strip-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.kb-strip-right {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 8px;
}

.kb-split {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: 46% 54%;
}

.kb-pane {
  display: flex;
  flex-direction: column;
  min-height: 0;
  padding: 20px 22px;
  gap: 14px;
  overflow-y: auto;
}

.kb-pane-left {
  background: var(--bg-left);
  border-right: 1px solid var(--border-line);
}

.kb-pane-right {
  background: var(--bg-right);
}

.kb-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--text-main);
  margin-bottom: 4px;
}

.kb-sub {
  font-size: 12px;
  color: var(--text-faint);
  line-height: 1.5;
}

.kb-doc-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.kb-doc-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(163, 230, 53, 0.08);
  border: 1px solid rgba(163, 230, 53, 0.22);
  color: var(--text-main);
  font-size: 12px;
}

.kb-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--accent-green);
}

.kb-chip-count {
  color: var(--accent-green);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11px;
}

.kb-empty-hint {
  font-size: 12px;
  color: var(--text-muted);
  padding: 9px 12px;
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.02);
  border: 1px dashed var(--border-input);
}

.kb-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.kb-field-grow {
  flex: 1;
  min-height: 220px;
}

.kb-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.kb-label {
  font-size: 12px;
  color: var(--text-muted);
}

.kb-char-count {
  font-size: 11px;
  color: var(--text-faint);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
}

.kb-input,
.kb-select,
.kb-textarea {
  background: #16181D;
  border: 1px solid var(--border-input);
  border-radius: var(--radius-md);
  color: var(--text-main);
  font-size: 13px;
  padding: 8px 11px;
  outline: none;
  transition: border-color 0.15s ease;
}

.kb-input:focus,
.kb-select:focus,
.kb-textarea:focus {
  border-color: rgba(163, 230, 53, 0.55);
}

.kb-textarea {
  flex: 1;
  resize: none;
  line-height: 1.6;
  font-family: inherit;
}

.kb-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.kb-alert {
  font-size: 12px;
  padding: 8px 12px;
  border-radius: var(--radius-md);
  line-height: 1.5;
}

.kb-alert.is-ok {
  background: rgba(163, 230, 53, 0.09);
  border: 1px solid rgba(163, 230, 53, 0.28);
  color: #bef264;
}

.kb-alert.is-err {
  background: rgba(239, 68, 68, 0.1);
  border: 1px solid rgba(239, 68, 68, 0.3);
  color: #fca5a5;
}

.kb-search-bar {
  display: flex;
  gap: 8px;
}

.kb-search-input {
  flex: 1;
}

.kb-select {
  width: 82px;
  cursor: pointer;
}

.kb-quick-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.kb-quick-label {
  font-size: 11.5px;
  color: var(--text-faint);
}

.kb-quick-btn {
  background: rgba(255, 255, 255, 0.03);
  border: 1px solid var(--border-line);
  color: var(--text-muted);
  font-size: 11.5px;
  padding: 4px 9px;
  border-radius: 999px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.kb-quick-btn:hover:not(:disabled) {
  border-color: rgba(163, 230, 53, 0.4);
  color: var(--text-main);
  background: rgba(163, 230, 53, 0.06);
}

.kb-results {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
}

.kb-placeholder {
  color: var(--text-faint);
  font-size: 12.5px;
  text-align: center;
  padding: 48px 20px;
  border: 1px dashed var(--border-line);
  border-radius: var(--radius-lg);
}

.kb-hit-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.kb-hit-card {
  background: #181A20;
  border: 1px solid var(--border-line);
  border-radius: var(--radius-lg);
  padding: 13px 15px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.kb-hit-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
}

.kb-hit-source {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--text-main);
  font-weight: 500;
}

.kb-hit-rank {
  color: var(--accent-green);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-weight: 600;
}

.kb-hit-score {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11.5px;
  color: var(--accent-green);
  background: rgba(163, 230, 53, 0.1);
  border: 1px solid rgba(163, 230, 53, 0.24);
  padding: 2px 7px;
  border-radius: 4px;
}

.kb-hit-content {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: inherit;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--text-body);
}

@media (max-width: 960px) {
  .kb-split {
    grid-template-columns: 1fr;
  }
  .kb-pane-left {
    border-right: none;
    border-bottom: 1px solid var(--border-line);
  }
}
</style>
