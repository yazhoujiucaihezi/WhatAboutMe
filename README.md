<div align="center">

<img src="https://capsule-render.vercel.app/api?type=waving&color=0:0d1117,50:1a3a5c,100:2d6a9f&height=220&section=header&text=WhatAboutMe%20%C2%B7%20%E5%85%B3%E6%88%91%E5%92%A9%E4%BA%8B&fontSize=42&fontColor=ffffff&fontAlignY=35&desc=Campus%20Notice%20Intelligence%20Agent&descSize=18&descAlignY=55&animation=fadeIn" width="100%"/>

<br>

**基于个人硬性画像、实时课表日程、Agentic RAG 校规混合检索与 LLM ReAct 推理引擎，自动筛选"与我有关"的校园通知**

<br>

<img src="https://img.shields.io/badge/JDK-21%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="JDK 21+"/>
<img src="https://img.shields.io/badge/Spring%20Boot-3.5.8-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot 3.5.8"/>
<img src="https://img.shields.io/badge/MyBatis--Plus-3.5.18-2B5B84?style=for-the-badge" alt="MyBatis-Plus 3.5.18"/>
<img src="https://img.shields.io/badge/DeepSeek%20%2F%20GLM--4-7C3AED?style=for-the-badge&logo=openai&logoColor=white" alt="DeepSeek / GLM-4"/>

<br>

<img src="https://img.shields.io/badge/Vue-3.5-4FC08D?style=for-the-badge&logo=vuedotjs&logoColor=white" alt="Vue 3.5"/>
<img src="https://img.shields.io/badge/Vite-6.x-646CFF?style=for-the-badge&logo=vite&logoColor=white" alt="Vite 6"/>
<img src="https://img.shields.io/badge/MySQL-8.0%2B-4479A1?style=for-the-badge&logo=mysql&logoColor=white" alt="MySQL 8.0+"/>
<img src="https://img.shields.io/badge/License-MIT-F5C518?style=for-the-badge" alt="MIT License"/>

<br><br>

[**核心亮点**](#-核心亮点) · [**界面预览**](#-界面预览) · [**系统架构**](#-系统技术架构) · [**研判流程**](#-多梯队智能研判流程) · [**离线评测**](#-离线评测基准30-条样本双模型对比) · [**快速启动**](#-快速启动) · [**数据库设计**](#-数据库设计)

</div>

<br>

---

## ✨ 核心亮点

### 传统方案 vs WhatAboutMe

| 维度 | 传统方案（关键词泛滥推送） | WhatAboutMe |
|:---:|:---:|:---|
| **筛选逻辑** | 关键词匹配，误报率高 | LLM ReAct Agent 逐条推理，工具调用查档、查课、查日程、查校规 |
| **外部校规引用** | 正文截断或未写全细则只能盲猜 | **Agentic RAG** — 仅在通知引用外部细则时按需触发 `search_policy` 混合检索 |
| **硬性条件** | 忽略或人工比对 | 自动核验 GPA、成绩、四六级、年级、专业等确定性门槛 |
| **日程冲突** | 完全不考虑 | 通知时间 ↔ 课表/考试自动冲突检测 |
| **信息不足** | 直接丢弃或误判 | **HITL 追问** — 挂起任务等用户补充后继续推理 |
| **结论可信度** | 黑盒，无法验证 | **QuoteVerifier** — 结论必须附带通知原文精确引用 |
| **可回放性** | 无 | 每步 Thought → Tool → Observation 完整落库 |

### 核心特性矩阵

<table>
<tr>
<td width="33%" valign="top">

**🔁 ReAct 推理循环**

`AgentEngine` 驱动 PLAN → TOOL_CALL → FINISH 完整推理链路，单任务最多 8 步，每步落库可回放、可续跑。

</td>
<td width="33%" valign="top">

**📅 双轨日程冲突检测**

`check_schedule_conflict` 工具同时核验 `specific_date` 一次性事件与 `weekday` 固定周课表，按区间重叠公式杜绝时间冲突误判。

</td>
<td width="33%" valign="top">

**🤝 HITL 挂起续跑**

信息不足时 Agent 主动 `ASK_USER` 挂起并释放线程，用户补充后 `wakeUp` + `submitResume` 注入上下文无缝续跑，24h 超时自动清理。

</td>
</tr>
<tr>
<td width="33%" valign="top">

**🛡️ QuoteVerifier 防幻觉门禁**

五步短路校验管线 + `NFKC` 双侧归一化确保每条结论引用逐字命中通知 `raw_text`，未通过自动打回重写，超限熔断。

</td>
<td width="33%" valign="top">

**🔍 全链路轨迹落库回放**

`agent_step` 表完整记录每步的 `thought`、`tool_name`、`args_json`、`tool_observation` 与 `reject_reason`，每步毫秒级短事务落库。

</td>
<td width="33%" valign="top">

**📚 Agentic RAG 校规混合检索**

零中间件纯 Java 实现滑动窗口切片、Gemini 向量余弦检索、2-gram 中文分词 TF-IDF 与 RRF（`k=60`）融合，注册为 `search_policy` 工具由 Agent 按需自主调用。

</td>
</tr>
<tr>
<td width="33%" valign="top">

**📊 混淆矩阵离线评测**

`eval_case` 人工标注真值驱动一键全量评测，输出 TP/FP/FN/TN、准确率、漏报率、引用通过率等完整指标，并附 Agentic RAG 隐含校规专项盲测。

</td>
<td width="33%" valign="top">

**🌐 双 RestClient 网络隔离**

`llmRestClient`（`@Primary`）直连国内 DeepSeek/GLM 主模型，`ragRestClient`（`@Qualifier`）独立配置本地代理访问 Gemini Embedding，互不干扰。

</td>
<td width="33%" valign="top">

**⚡ 同名覆盖热更新知识库**

前端「校规知识库」支持一键入库与 RRF 混合检索实时调试，`VectorStore.saveAll` 按 `docName` 自动去重覆盖并持久化至本地 JSON 索引。

</td>
</tr>
</table>

---

## 🖼️ 界面预览

**📋 通知库与投递** — 官网通知抓取同步 · 学生画像切换 · 通知详情预览 · 批量投递

![通知库与投递](docs/images/01-notices.png)

**🔬 研判工作台 · 结案卡片** — 确定性判定结论 · 截止时间解析 · 申报材料清单 · 逐句原文佐证

![研判工作台结案](docs/images/06-eval-samples.png)

**⚡ HITL 人机协同 · 补充确认后结案** — 档案缺失项经用户确认后注入上下文续跑并完成结案

![HITL唤醒结案](docs/images/02-tasks-detail.png)

**📊 离线评测基准 · 混淆矩阵与样本核验大盘** — 30 条标注集全量评测 · 混淆矩阵 · 原文引证与响应耗时

![离线评测仪表盘](docs/images/04-eval.png)

---

## 🏗️ 系统技术架构

```mermaid
flowchart TD
    subgraph FE["前端交互层 · Vue 3 + Vite 6"]
        NV["NoticesView 通知库与投递"]
        TV["TasksView 研判工作台"]
        SV["StepsView 推理轨迹回放"]
        KV["KnowledgeView 校规知识库与混合检索"]
        EV["EvalView 离线评测"]
    end

    subgraph BE["后端业务层 · Spring Boot 3.5.8"]
        CTRL["REST Controller (Notice / Task / User / Knowledge / Eval)"]
        SVC["Service 层 (TaskService / PolicyKnowledgeService / EvalService)"]
        WK["AgentWorker (有界线程池 + CAS 抢单 / 唤醒)"]
        AE["AgentEngine (ReAct 主循环 + 短事务 + 熔断护栏)"]
        PB["PromptBuilder (结构化 Prompt 与轨迹重建)"]
        LC["LlmClient (llmRestClient @Primary)"]
        QV["QuoteVerifier (NFKC 归一化原文佐证门禁)"]
        TB["ToolRegistry (Spring 集合注入工具路由)"]
        SCH["AgentSchedulerJob (僵尸任务自愈 & 超时清理)"]
    end

    subgraph TOOLS["只读核验工具集 · com.box.agent.tool"]
        PT["get_student_profile (档案 / 年级 / 挂科)"]
        CT["search_courses (已修课程与成绩)"]
        ST["check_schedule_conflict (双轨日程冲突)"]
        RT["search_policy (Agentic RAG 校规混合检索)"]
    end

    subgraph RAG["自研纯 Java RAG 检索引擎 · com.box.rag"]
        TC["TextChunker (滑动窗口切片)"]
        EC["EmbeddingClient (ragRestClient 独立代理)"]
        VS["VectorStore (余弦相似度 + JSON 持久化)"]
        KR["KeywordRetriever (2-gram 分词 + TF-IDF)"]
        RRF["RrfFusion (倒数排名融合 k=60)"]
    end

    subgraph INFRA["基础设施"]
        MySQL[("MySQL 8.0 (7 张业务表 / 状态机与心跳)")]
        IDX[("policy-rag-index.json (本地向量索引)")]
        LLM["主对话 LLM API (DeepSeek / GLM-4)"]
        EMB["Embedding API (Gemini gemini-embedding-001)"]
    end

    NV --> CTRL
    TV --> CTRL
    SV --> CTRL
    KV --> CTRL
    EV --> CTRL
    CTRL --> SVC
    SVC --> WK
    SVC --> TC
    SVC --> VS
    SVC --> KR
    SVC --> RRF
    WK --> AE
    SVC --> MySQL
    AE --> PB
    PB --> LC
    LC --> LLM
    AE --> TB
    AE --> QV
    AE --> MySQL
    TB --> PT
    TB --> CT
    TB --> ST
    TB --> RT
    RT --> SVC
    EC --> EMB
    VS --> IDX
    PT --> MySQL
    CT --> MySQL
    ST --> MySQL
    SCH --> MySQL
    SCH --> WK
```

---

## 🔄 多梯队智能研判流程

```mermaid
flowchart TD
    START(["通知投递 PENDING"]) --> CLAIM["AgentWorker CAS 抢单 -> RUNNING"]
    CLAIM --> PLAN["Step 1: PLAN 拆解硬门槛 / 软条件 / 缺失信息"]
    PLAN --> TOOL["Step 2+: TOOL_CALL 核验档案 / 课程 / 日程"]
    TOOL --> REPEAT{"同工具重复调用?"}
    REPEAT -->|"第 3 次"| WARN["回注系统纠偏警告"]
    WARN --> TOOL
    REPEAT -->|"第 4 次"| FAIL_REP(["FAILED: tool_repeat"])
    REPEAT -->|"正常 <= 2 次"| CHECK{"全部硬门槛是否可判定?"}

    CHECK -->|"全部满足 / 存在不满足"| FINISH["FINISH 输出 finalCard"]
    CHECK -->|"关键信息缺失"| ASK["ASK_USER 挂起 WAITING_CONFIRM 并释放线程"]
    ASK -->|"用户补充回答"| RESUME["confirm -> wakeUp -> submitResume 续跑"]
    RESUME --> CHECK
    ASK -->|"24h 超时未回复"| FAIL_TO(["FAILED: timeout"])

    FINISH --> QV{"QuoteVerifier 原文佐证校验"}
    QV -->|"全部通过"| DONE(["DONE 结论卡片入库"])
    QV -->|"校验未通过"| REJECT["记 REJECT 与 reject_reason 打回重写"]
    REJECT -->|"未达上限 2 次"| TOOL
    REJECT -->|"达到上限"| FAIL_Q(["FAILED: quote_invalid"])
```

---

## 🔀 任务状态机

```mermaid
stateDiagram-v2
    [*] --> PENDING : 批量投递 (uk_user_notice 幂等)
    PENDING --> RUNNING : claimPending CAS 抢单
    RUNNING --> WAITING_CONFIRM : ASK_USER 挂起并释放线程
    RUNNING --> DONE : FINISH 且 QuoteVerifier 通过
    RUNNING --> FAILED : step_limit / tool_repeat / quote_invalid / ambiguous / 异常

    WAITING_CONFIRM --> RUNNING : wakeUp + submitResume 唤醒续跑
    WAITING_CONFIRM --> FAILED : 24h 超时 (AgentSchedulerJob)

    RUNNING --> PENDING : 心跳超时僵尸自愈 (resetToPending)
    FAILED --> PENDING : 手动重试 (resetForRetry)
    DONE --> PENDING : 手动重试 (resetForRetry)

    state RUNNING {
        direction LR
        [*] --> PLAN
        PLAN --> TOOL_CALL : 条件拆解完毕
        TOOL_CALL --> TOOL_CALL : 多轮只读工具核验
        TOOL_CALL --> FINISH : 生成 finalCard
        FINISH --> REJECT : QuoteVerifier 驳回
        REJECT --> TOOL_CALL : 按 reject_reason 修正
    }
```

---

## 🛡️ QuoteVerifier 防幻觉校验管线

每条结论在落库 `DONE` 前必须通过以下 **五步短路校验**，任何一步未通过即记为 `REJECT` 并把具体 `reject_reason` 喂回给模型重写；连续打回达到 `max-quote-reject=2` 次直接熔断为 `FAILED(quote_invalid)`。

| 步骤 | 校验规则 | 失败动作 |
|:---:|:---|:---|
| **①** | `finalCard` 非空且能反序列化为 `FinalCardDTO` | REJECT：要求模型按标准结构重新输出 |
| **②** | `applicable` 必须为明确的 `true` / `false` — 禁止为 `null` | REJECT：要求给出明确判定 |
| **③** | `reason` 不能为空白 — 必须给出核心依据说明 | REJECT：要求补充研判理由 |
| **④** | `evidenceQuotes` 至少包含 **1 条**原文引用（不适用时同样必填） | REJECT：要求补充原文依据 |
| **⑤** | 每条引用经 `NFKC` 双侧归一化后有效字符 **≥ 4 字**，且 **substring 精确命中** `notice.raw_text` | REJECT：指名贴出未命中的引用并要求逐字复制 |

> [!NOTE]
> `normalize` 双侧归一化处理包括：`Normalizer.Form.NFKC` 全角转半角（含全角数字/字母/括号）、统一中文句号与引号、去除所有空白符与全角空格、统一小写，确保模型微调排版不造成误杀，同时彻底杜绝编造引用。

---

## 📊 典型研判场景示例

| 通知场景 | 关键条件 | 学生画像 | 判定路径 | 结果 |
|:---|:---|:---|:---|:---:|
| 信息工程学院新生特等奖学金 | GPA ≥ 3.50，排名前 10%，无挂科 | GPA 3.60，前 10%，无挂科 | **Easy** 梯队：硬性条件全满足 | ✅ 适用 |
| 大一新生编程摸底考试（周二 14:00） | 大一计科新生，指定时间 | 周二 14:00-17:00 有课 | **Middle** 梯队：日程冲突 | ❌ 不适用 |
| 英语演讲精英班选拔 | 外国语学院限定 | 计科专业，非外院学生 | **Middle** 梯队：学院限定不符 | ❌ 不适用 |
| 先锋训练营（需笔记本电脑 + 跨校区意愿） | 计科大一 + 设备 + 意愿 | 身份匹配，设备/意愿未知 | **Hard** 梯队：HITL 追问补全 → 用户确认 | ✅ 适用 |
| 退役大学生士兵学费减免 | 退役士兵身份 | 普通新生 | **Middle** 梯队：身份不符 | ❌ 不适用 |
| 冬季寒假棉被补贴 | 困难生认定 | `is_needy=false` | **Middle** 梯队：非困难生 | ❌ 不适用 |

---

## 📈 离线评测基准（30 条样本双模型对比）

基于同一套后端代码、同一份 30 条人工标注样本集（`eval_case`），使用 `EvalServiceImpl` 3 线程并发执行双模型 A/B 对照评测：

| 评测维度 | `glm-4-flash` | `deepseek-chat` | 对比变化 |
|:---|:---:|:---:|:---|
| **30 题总耗时（3 并发）** | 474.5 s | **43.2 s** | 提速 **11.0 倍** |
| **单题平均耗时** | 45.92 s | **3.94 s** | 延迟降低 **91.4%** |
| **平均推理步数** | 5.57 步 | **2.00 步** | 推理轮次减少 **64.1%** |
| **任务失败率（`FAILED`）** | 73.33%（22 / 30） | **0.00%（0 / 30）** | 失败率 **73.3% → 0%** |
| **成功结案（`DONE`）** | 23.33%（7 / 30） | **86.67%（26 / 30）** | 结案覆盖度提升 **3.7 倍** |
| **人工追问（`WAITING_CONFIRM`）** | 3.33%（1 / 30） | **13.33%（4 / 30）** | 4 条均为真实缺失字段，拒绝猜测 |
| **已结案适用性准确率** | 100.00%（7 / 7） | **96.15%（25 / 26）** | 混淆矩阵 `TP=11, TN=14, FP=0, FN=1` |
| **误报率（FPR）** | 0.00%（0 / 4） | **0.00%（0 / 14）** | **全程零误报** |
| **截止日期 / 原文引证通过率** | 已结案 100%（全量 23.3%） | **已结案 100%（全量 86.7%）** | 全部通过 `QuoteVerifier` |

**关键归因结论：**
- **护栏有效性验证**：`glm-4-flash` 的 22 例失败中有 21 例为 `tool_repeat`（拿到工具结果后仍反复复读同一工具），均被 `AgentEngine` 三档重复调用护栏精准截断，避免空耗全部 8 步上限与 Token。
- **人机协同（HITL）精度**：`deepseek-chat` 触发的 4 条 `WAITING_CONFIRM` 全部属于学生档案未收录维度（留学生身份、政治面貌、课外开发意愿、软著/专利），模型选择挂起追问而非幻觉猜测。
- **唯一漏报（`FN=1`）归因**：为评测当天日期（`2026-11-30`）已晚于样本报名截止日（`2026-11-28`），模型据此判定当前已过期不可报名，体现出时间边界感知能力。

### 🎯 Agentic RAG 隐含校规专项评测（8 条成对盲测 · `v2-rag`）

针对「通知正文仅提及“详见《2026本科生奖学金评定细则》”、未写明具体硬性门槛」的高难场景，构造 8 组正反成对盲测样本（覆盖国奖排名、励志奖困难生+排名、校级一等/三等奖与单项突破奖兼得对照、二甲医院体测免测认定），验证 `search_policy` 自主检索与多工具/HITL 协同能力：

| 评测指标 | 精简版细则（缺条款） | 修订完整版细则（同名热更新后） | 说明 |
|:---|:---:|:---:|:---|
| **`search_policy` 自主触发率** | **100%（8 / 8）** | **100%（8 / 8）** | 均在未写全细则时主动调用；已逾期通知则智能短路跳过省 Token |
| **结案率（含 HITL 补充确认）** | **100%（8 / 8）** | **100%（8 / 8）** | 4 题因档案缺失综测排名/已获奖项/证明，触发 HITL 追问后全部结案 |
| **适用性判定准确率** | 87.5%（7 / 8） | **100.0%（8 / 8）** | 精简版未收录“一等奖不可兼得”条款，模型忠实原文未胡编；热更新补全后秒判准确 |
| **`QuoteVerifier` 一次通过率** | **100%（0 打回）** | **100%（0 打回）** | `evidenceQuotes` 严格取自通知原文，校规依据写入 `reason`，零冲突 |
| **平均推理步数** | 3.25 步 | **3.13 步** | `PLAN → search_policy → (profile/HITL) → FINISH` 高效闭环 |

<details>
<summary><strong>📋 8 题隐含校规专项盲测逐题明细</strong></summary>

| 编号 | 场景与测试学生 | 期望 | 实测 | 协同工具链 | 归因说明 |
|:---:|:---|:---:|:---:|:---|:---|
| R1 | 国奖 · 排名达标（赵一鸣 2%） | ✅ | ✅ | `search_policy` → `search_courses` → HITL | 查到前 10% + 综测前 10% 门槛，追问补齐综测排名后结案 |
| R2 | 国奖 · 排名超线无破格（王雨 23%） | ❌ | ❌ | `search_policy` | 召回“前 10%”硬门槛，直接判定 23% 不达标 |
| R3 | 励志奖 · 困难生+前 30%（王雨 23%） | ✅ | ✅ | `search_policy` → `get_student_profile` | 查细则确认前 30% + 无挂科，再查档确认 `failedCount=0` |
| R4 | 励志奖 · 非困难生高排名（李昂 7%） | ❌ | ❌ | `search_policy` | 召回“仅限家庭经济困难学生”，精准拒掉非困难生 |
| R5 | 励志奖 · 排名超线（周航 88%） | ❌ | ❌ | `search_policy` | 困难生与前 30% 双不满足，2 步快速结案 |
| R6 | 兼得 · 已获校级一等+单项突破奖 | ❌ | ❌ | `search_policy` | 修订细则同名覆盖热更新后，精准识别“一等奖不可兼得” |
| R7 | 兼得 · 已获校级三等+单项突破奖 | ✅ | ✅ | `get_student_profile` → `search_policy` → HITL | 精准识别“仅三等奖可与单项突破奖兼得” |
| R8 | 体测免测 · 二甲医院证明（孙雅） | ✅ | ✅ | `get_student_profile` → `search_policy` → HITL | 命中体测免测条款并核验无挂科，判定可参评校级一等奖 |

</details>

---

## 🛠️ 技术栈

| 层级 | 技术 | 版本 | 说明 |
|:---|:---|:---:|:---|
| **后端框架** | Spring Boot | `3.5.8` | Web + RestClient + Validation + Scheduling |
| **ORM** | MyBatis-Plus | `3.5.18` | 条件构造器 + 注解式 CAS 条件更新 |
| **数据库** | MySQL | `8.0+` | InnoDB，utf8mb4，7 张业务表（含状态机与心跳） |
| **爬虫** | Jsoup | `1.17.2` | 校园通知公告页抓取 |
| **代码简化** | Lombok | `1.18.46` | JDK 25 兼容版 |
| **前端框架** | Vue 3 | `^3.5.0` | Composition API, `<script setup>` |
| **构建工具** | Vite | `^6.0.0` | 开发服务器 + HMR + 生产打包 |
| **路由** | Vue Router | `^4.4.0` | History 模式，懒加载 |
| **UI 风格** | 手工 CSS | — | Dark Slate Glassmorphism 设计体系 |
| **LLM** | 智谱 GLM-4 / DeepSeek-V3 | — | OpenAI 兼容 Chat Completions + ReAct JSON 协议 |
| **JDK** | OpenJDK | `21+`（实际 25） | `maven-compiler-plugin` 配置 `proc=full` |

---

## 🚀 快速启动

### 环境要求

| 依赖 | 版本 | 备注 |
|:---|:---:|:---|
| JDK | `21+`（推荐 25） | Lombok 1.18.46 需要 |
| Node.js | `18+` | 前端构建 |
| MySQL | `8.0+` | utf8mb4 字符集 |
| Maven | `3.9+` | 或通过 IDE 内置 Maven |

### Step 1 · 数据库

```bash
mysql -u root -p < backend/sql/schema.sql     # 建库建表（含 CREATE DATABASE）
mysql -u root -p whataboutme < backend/sql/seed.sql   # 种子数据（可选）
```

### Step 2 · 后端

```bash
# 设置 LLM API Key（必须）
export LLM_API_KEY="sk-your-key-here"          # Bash
# $env:LLM_API_KEY="sk-your-key-here"          # PowerShell

cd backend
mvn spring-boot:run                            # 或 IntelliJ IDEA 直接运行
```

### Step 3 · 前端

```bash
cd frontend
npm install
npm run dev                                    # → http://localhost:5173
```

> [!IMPORTANT]
> `LLM_API_KEY` 必须通过环境变量注入。支持两种 LLM 后端：
> - **DeepSeek**：`LLM_BASE_URL=https://api.deepseek.com/chat/completions`，`LLM_MODEL=deepseek-chat`
> - **智谱 GLM**：`LLM_BASE_URL=https://open.bigmodel.cn/api/paas/v4/chat/completions`，`LLM_MODEL=glm-4-flash`
>
> Vite 开发服务器已配置 `/api` 代理到 `http://localhost:8080`，无需额外处理跨域。

<details>
<summary><strong>📄 完整 application.yml 参考配置</strong></summary>

```yaml
server:
  port: 8080

spring:
  application:
    name: whataboutme

  datasource:
    driver-class-name: com.mysql.cj.jdbc.Driver
    url: jdbc:mysql://localhost:3306/whataboutme?useUnicode=true&characterEncoding=utf8&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai
    username: ${DB_USERNAME:root}
    password: ${DB_PASSWORD:root}

  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      timeout: 2000ms

mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true
  global-config:
    banner: false
    db-config:
      id-type: auto

# Agent 配置（与 com.box.config.AgentProperties 一一对应）
whataboutme:
  llm-base-url: ${LLM_BASE_URL:https://api.deepseek.com/chat/completions}
  llm-api-key: ${LLM_API_KEY:your-api-key-here}
  llm-model: ${LLM_MODEL:deepseek-chat}
  llm-timeout-seconds: 90

  max-steps: 8                     # 单任务最大推理步数
  max-quote-reject: 2              # 引用校验最多打回次数
  max-ask-user: 1                  # 追问用户次数上限
  max-notice-chars: 8000           # 通知正文截断长度

  confirm-timeout-minutes: 1440    # WAITING_CONFIRM 超时（分钟）
  heartbeat-timeout-minutes: 2     # 僵尸任务心跳超时
  batch-max-size: 50               # 批量投递上限
  prompt-version: v2-rag           # 提示词版本号（含 search_policy 工具）

# Agentic RAG 校规知识库配置（与 com.box.rag.config.RagProperties 对应）
rag:
  api-key: ${GEMINI_API_KEY:your-gemini-key}
  embedding-url: https://generativelanguage.googleapis.com/v1beta/openai/embeddings
  embedding-model: gemini-embedding-001
  proxy-host: ${RAG_PROXY_HOST:127.0.0.1}   # 留空则直连
  proxy-port: ${RAG_PROXY_PORT:17897}
  chunk-size: 300
  chunk-overlap: 50
  top-k: 3
  rrf-k: 60
  index-path: data/policy-rag-index.json
```

</details>

---

## 🗄️ 数据库设计

7 张业务表，全部单表操作，无 JOIN，MyBatis-Plus 条件构造器驱动。

| 表名 | 职责 | 核心字段 |
|:---|:---|:---|
| `user_profile` | 学生基础档案 | `gpa`, `gpa_rank_pct`, `is_needy`, `cet4_score`, `cet6_score` |
| `completed_course` | 已修课程记录 | `course_name`, `score`, `is_pass`, `term` |
| `user_schedule` | 个人日程 | `specific_date`, `weekday`, `start_time`, `end_time`, `event_type` |
| `notice` | 校园通知原文 | `raw_text`（QuoteVerifier 比对源）, `deadline` |
| `agent_task` | 筛选任务状态机 | `status`, `card_json`, `confirm_question`, `user_answer`, `ask_count` |
| `agent_step` | Agent 单步轨迹 | `seq`, `phase`, `thought`, `tool_name`, `args_json`, `tool_observation`, `reject_reason` |
| `eval_case` | 离线评测样本 | `expected_applicable`, `expected_deadline`, `label_note` |

<details>
<summary><strong>📋 完整表结构与字段说明</strong></summary>

#### user_profile — 学生基础档案

| 字段 | 类型 | 说明 |
|:---|:---|:---|
| `id` | BIGINT PK | 主键 |
| `user_code` | VARCHAR(32) UK | 学号 |
| `name` | VARCHAR(32) | 姓名 |
| `enroll_year` | INT | 入学年份（年级由代码换算） |
| `college` | VARCHAR(64) | 学院 |
| `major` | VARCHAR(64) | 专业 |
| `gpa` | DECIMAL(3,2) | 绩点（满分 5.00） |
| `gpa_rank_pct` | INT | 排名百分比（前 10% 存 10） |
| `is_needy` | TINYINT(1) | 困难生认定 |
| `cet4_score` / `cet6_score` | INT | 四六级成绩 |

#### completed_course — 已修课程

| 字段 | 类型 | 说明 |
|:---|:---|:---|
| `user_id` | BIGINT FK | 关联 user_profile |
| `course_name` | VARCHAR(64) | 课程名称 |
| `course_type` | VARCHAR(16) | REQUIRED / ELECTIVE / GENERAL |
| `credits` | DECIMAL(3,1) | 学分 |
| `score` | DECIMAL(5,1) | 百分制成绩 |
| `is_pass` | TINYINT(1) | 是否通过 |
| `term` | VARCHAR(32) | 修读学期 |

#### user_schedule — 个人日程

| 字段 | 类型 | 说明 |
|:---|:---|:---|
| `user_id` | BIGINT FK | 关联 user_profile |
| `specific_date` | DATE | 一次性事件日期（NULL = 周重复） |
| `weekday` | TINYINT | 星期几 1-7 |
| `start_time` / `end_time` | TIME | 起止时间 |
| `event_type` | VARCHAR(16) | COURSE / EXAM / ACTIVITY / OTHER |
| `note` | VARCHAR(128) | 事项说明 |

#### notice — 通知原文

| 字段 | 类型 | 说明 |
|:---|:---|:---|
| `title` | VARCHAR(128) | 通知标题 |
| `dept` | VARCHAR(64) | 发布部门 |
| `raw_text` | MEDIUMTEXT | 完整正文（原样存储，不清洗） |
| `source_url` | VARCHAR(512) | 原文链接 |
| `published_at` | DATETIME | 发布时间 |
| `deadline` | DATE | 截止日期 |

#### agent_task — 筛选任务状态机

| 字段 | 类型 | 说明 |
|:---|:---|:---|
| `user_id` / `notice_id` | BIGINT FK UK | 幂等唯一约束 |
| `status` | VARCHAR(20) | PENDING / RUNNING / WAITING_CONFIRM / DONE / FAILED |
| `batch_no` | VARCHAR(32) | 批次号 |
| `confirm_question` | TEXT | 追问内容 |
| `user_answer` | TEXT | 用户补充回答 |
| `ask_count` | INT | 已追问次数 |
| `card_json` | TEXT | 结论卡片 JSON |
| `step_cnt` / `quote_reject_cnt` | INT | 步数 / 打回次数 |
| `prompt_tokens` / `completion_tokens` | INT | Token 用量 |
| `model` / `prompt_version` | VARCHAR | 模型标识 / 提示词版本 |
| `heartbeat_at` / `expire_at` | DATETIME | 心跳 / 超时时间 |

#### agent_step — 单步轨迹

| 字段 | 类型 | 说明 |
|:---|:---|:---|
| `task_id` | BIGINT FK | 关联 agent_task |
| `seq` | INT UK | 步号（从 1 递增） |
| `phase` | VARCHAR(16) | PLAN / TOOL_CALL / ASK_USER / FINISH / REJECT |
| `thought` | TEXT | 模型推理内容 |
| `tool_name` | VARCHAR(64) | 调用的工具名 |
| `args_json` | TEXT | 工具入参 JSON |
| `tool_observation` | TEXT | 工具返回原文 |
| `reject_reason` | TEXT | 引用校验驳回原因（REJECT 阶段） |
| `latency_ms` | INT | 本步耗时 |

#### eval_case — 离线评测样本

| 字段 | 类型 | 说明 |
|:---|:---|:---|
| `notice_id` / `user_id` | BIGINT FK UK | 联合唯一 |
| `expected_applicable` | TINYINT(1) | 人工标注是否适用 |
| `expected_deadline` | DATE | 人工标注截止日期 |
| `label_note` | VARCHAR(255) | 标注理由 |

</details>

---

<details>
<summary><strong>📁 完整项目目录结构</strong></summary>

```
WhatAboutMe/
├── backend/
│   ├── pom.xml                              # Maven 构建，Spring Boot 3.5.8
│   ├── sql/
│   │   ├── schema.sql                       # 7 张表建表脚本
│   │   ├── seed.sql                         # 基础种子数据
│   │   └── seed-users-extra.sql             # 扩展学生档案
│   └── src/main/java/com/box/
│       ├── WhatAboutMeApplication.java      # 启动类
│       ├── agent/
│       │   ├── AgentEngine.java             # ReAct 推理主循环 + 短事务 + 双护栏
│       │   ├── AgentWorker.java             # 异步执行器（CAS 抢单 submit / 唤醒 submitResume）
│       │   ├── AgentSchedulerJob.java       # 僵尸任务自愈 & 确认超时巡检
│       │   ├── AgentExecutorConfig.java     # 有界线程池与优雅停机配置
│       │   ├── LlmClient.java               # Spring RestClient 调用大模型与 JSON 剥壳解析
│       │   ├── PromptBuilder.java           # System/User Prompt 与历史轨迹重建
│       │   ├── QuoteVerifier.java           # 原文佐证五步短路防幻觉门禁
│       │   └── tool/
│       │       ├── AgentTool.java           # 只读核验工具统一接口
│       │       ├── ToolRegistry.java        # Spring 集合注入式工具路由总线
│       │       ├── ProfileTool.java         # get_student_profile
│       │       ├── CourseTool.java          # search_courses
│       │       ├── ScheduleTool.java        # check_schedule_conflict
│       │       └── PolicyRagTool.java       # search_policy（Agentic RAG 校规检索工具）
│       ├── rag/                             # 自研零中间件纯 Java 混合检索引擎
│       │   ├── config/RagProperties.java    # rag.* 配置绑定
│       │   ├── model/DocumentChunk.java     # 切片与向量实体
│       │   ├── client/EmbeddingClient.java  # Gemini Embedding 客户端（@Qualifier 独立代理）
│       │   ├── core/TextChunker.java        # 滑动窗口切片器
│       │   ├── core/KeywordRetriever.java   # 2-gram 中文分词 + 简化 TF-IDF
│       │   ├── core/RrfFusion.java          # 倒数排名融合（RRF, k=60）
│       │   └── store/VectorStore.java       # 内存余弦检索 + 同名去重 + JSON 持久化
│       ├── config/
│       │   ├── AgentProperties.java         # whataboutme.* 配置与 system-prompt 绑定
│       │   └── RestClientConfig.java        # 双 RestClient 隔离（直连 LLM + 代理 RAG）
│       ├── controller/
│       │   ├── NoticeController.java        # 通知 CRUD + 爬虫 + 重置
│       │   ├── TaskController.java          # 任务投递 / 状态 / HITL 确认 / 重试
│       │   ├── UserController.java          # 学生档案管理
│       │   ├── KnowledgeController.java     # 校规知识库入库 / 状态 / 混合检索调试
│       │   └── EvalController.java          # 离线评测
│       ├── entity/                          # 7 个实体（对应 7 张表）
│       ├── mapper/                          # MyBatis-Plus Mapper（含 CAS 条件更新 SQL）
│       ├── service/ & service/impl/         # 业务逻辑层（TaskServiceImpl / EvalServiceImpl 等）
│       ├── dto/                             # 请求与结论卡片 DTO
│       ├── vo/                              # 响应 VO
│       ├── converter/                       # 对象转换器
│       └── common/                          # Result / BizException / ErrorCode / StepPhase / TaskStatus
├── frontend/
│   ├── package.json                         # Vue 3.5 + Vite 6
│   ├── vite.config.js                       # 开发代理 /api → localhost:8080
│   ├── index.html                           # SPA 入口
│   └── src/
│       ├── main.js                          # 应用挂载
│       ├── App.vue                          # 顶部导航栏 + 会话管理
│       ├── router.js                        # 路由：/notices /tasks /knowledge /eval
│       ├── styles.css                       # Dark Glassmorphism 设计体系
│       ├── api/index.js                     # 统一请求层 + 状态元数据
│       └── views/
│           ├── NoticesView.vue              # 通知库与投递
│           ├── TasksView.vue                # 研判工作台（Master-Detail）
│           ├── StepsView.vue                # ReAct 推理轨迹回放
│           ├── KnowledgeView.vue            # 校规知识库入库与 RRF 混合检索调试台
│           └── EvalView.vue                 # 离线评测仪表盘
├── backup/                                  # 数据库备份
├── docs/
│   └── images/                              # 界面截图
└── README.md
```

</details>

---

## 🗺️ Roadmap

- [x] ReAct Agent 推理引擎（PLAN → TOOL_CALL → FINISH 完整循环）
- [x] QuoteVerifier 五步原文佐证防幻觉门禁（NFKC 双侧归一化 + `reject_reason` 打回重写）
- [x] 工具重复调用三档防死循环护栏（第 3 次纠偏警告，第 4 次 `TOOL_REPEAT` 熔断）
- [x] HITL 人机协同追问状态机（ASK_USER → WAITING_CONFIRM → 唤醒续跑）
- [x] 双轨日程冲突检测（固定周课表 + 一次性事件）
- [x] AgentSchedulerJob 僵尸任务巡检与自愈
- [x] 离线评测基准（混淆矩阵 + 多维指标）
- [x] Dark Slate Glassmorphism 前端设计体系
- [x] **Agentic RAG 增强**：零中间件纯 Java 混合检索（Vector + 2-gram TF-IDF + RRF）+ `PolicyRagTool` 按需校规核验 + 前端知识库工作台
- [ ] 多用户档案对比研判（同一通知 × N 份画像并行）
- [ ] SSE / WebSocket 实时推理进度推送

---

<div align="center">

**WhatAboutMe · 关我咩事** — 让每条通知都找到它该找的人

<sub>Built with ☕ Java 21+ & 💚 Vue 3 & 🧠 LLM ReAct Agent</sub>

<br>

[MIT License](LICENSE)

</div>

<img src="https://capsule-render.vercel.app/api?type=waving&color=0:0d1117,50:1a3a5c,100:2d6a9f&height=100&section=footer" width="100%"/>
