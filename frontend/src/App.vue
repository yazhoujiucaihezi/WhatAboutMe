<script setup>
import { provide, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

const KEY = 'wam.userId'
const saved = localStorage.getItem(KEY)
const userId = ref(saved ? Number(saved) : null)

function setUserId(id) {
  if (id === null || id === undefined || id === '') {
    userId.value = null
    return
  }
  const n = Number(id)
  userId.value = Number.isFinite(n) ? n : null
}

watch(userId, (v) => {
  if (v) localStorage.setItem(KEY, String(v))
  else localStorage.removeItem(KEY)
})

// 全局共享当前学生，Notices 页选择、Tasks 页消费
provide('session', { userId, setUserId })

const route = useRoute()

const nav = [
  { to: '/notices', label: '通知库与投递', base: '/notices' },
  { to: '/tasks', label: '研判工作台', base: '/tasks' },
  { to: '/eval', label: '离线评测', base: '/eval' }
]

const isActive = (item) => route.path === item.base || route.path.startsWith(item.base + '/')
</script>

<template>
  <div class="app">
    <header class="topbar">
      <div class="brand">WhatAboutMe<span>定向通知条件核验 Agent</span></div>
      <div class="topbar-right">当前学生 ID：{{ userId ?? '未选择' }}</div>
    </header>

    <aside class="side">
      <RouterLink
        v-for="item in nav"
        :key="item.to"
        :to="item.to"
        class="nav-item"
        :class="{ active: isActive(item) }"
      >
        {{ item.label }}
      </RouterLink>
      <div class="side-foot">
        任务状态：PENDING / RUNNING / WAITING_CONFIRM / DONE / FAILED
      </div>
    </aside>

    <main class="main">
      <RouterView />
    </main>
  </div>
</template>
