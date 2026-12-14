<script setup>
import { provide, ref, watch, computed } from 'vue'
import { useRoute } from 'vue-router'
import { api } from './api'

const KEY = 'wam.userId'
const saved = localStorage.getItem(KEY)
const userId = ref(saved ? Number(saved) : null)
const users = ref([])
const currentUser = computed(() => users.value.find(u => u.id === userId.value) || null)

async function loadUsers() {
  try {
    const list = await api.listUsers()
    users.value = Array.isArray(list) ? list : []
    if (!userId.value && users.value.length) setUserId(users.value[0].id)
  } catch (e) {}
}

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

provide('session', { userId, setUserId })
loadUsers()

const route = useRoute()

const nav = [
  { to: '/notices',   label: '通知库与投递', base: '/notices',   icon: 'inbox' },
  { to: '/tasks',     label: '研判工作台',   base: '/tasks',     icon: 'layout' },
  { to: '/knowledge', label: '校规知识库',   base: '/knowledge', icon: 'book' },
  { to: '/eval',      label: '离线评测',     base: '/eval',      icon: 'gauge' }
]

const isActive = (item) => route.path === item.base || route.path.startsWith(item.base + '/')
</script>

<template>
  <div class="app">
    <!-- 顶部 52px 一体化工具栏 (带极微弱环境微光) -->
    <header class="topbar">
      <div class="brand">
        <!-- 扣图乌龟透明 Logo -->
        <img src="/turtle-logo.png" alt="关我咩事 Logo" class="brand-turtle-logo" />
        <span class="brand-text">关我咩事</span>
        <span class="brand-agent-badge">AGENT</span>
      </div>

      <nav class="topbar-nav">
        <RouterLink
          v-for="item in nav"
          :key="item.to"
          :to="item.to"
          class="nav-tab"
          :class="{ active: isActive(item) }"
        >
          <!-- Lucide 细线条图标 -->
          <svg v-if="item.icon === 'inbox'" class="tab-icon" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <polyline points="22 12 16 12 14 15 10 15 8 12 2 12"></polyline>
            <path d="M5.45 5.11L2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z"></path>
          </svg>
          <svg v-else-if="item.icon === 'layout'" class="tab-icon" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <rect x="3" y="3" width="18" height="18" rx="2" ry="2"></rect>
            <line x1="3" y1="9" x2="21" y2="9"></line>
            <line x1="9" y1="21" x2="9" y2="9"></line>
          </svg>
          <svg v-else-if="item.icon === 'book'" class="tab-icon" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M4 19.5v-15A2.5 2.5 0 0 1 6.5 2H20v20H6.5a2.5 2.5 0 0 1 0-5H20"></path>
          </svg>
          <svg v-else-if="item.icon === 'gauge'" class="tab-icon" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="m12 14 4-4"></path>
            <path d="M3.34 19a10 10 0 1 1 17.32 0"></path>
          </svg>
          {{ item.label }}
        </RouterLink>
      </nav>

      <div class="topbar-right">
        <a
          href="https://github.com/yazhoujiucaihezi"
          target="_blank"
          rel="noreferrer"
          class="topbar-watermark"
          title="GitHub @yazhoujiucaihezi"
        >
          <svg width="14" height="14" viewBox="0 0 16 16" fill="currentColor">
            <path d="M8 0C3.58 0 0 3.58 0 8c0 3.54 2.29 6.53 5.47 7.59.4.07.55-.17.55-.38 0-.19-.01-.82-.01-1.49-2.01.37-2.53-.49-2.69-.94-.09-.23-.48-.94-.82-1.13-.28-.15-.68-.52-.01-.53.63-.01 1.08.58 1.23.82.72 1.21 1.87.87 2.33.66.07-.52.28-.87.51-1.07-1.78-.2-3.64-.89-3.64-3.95 0-.87.31-1.59.82-2.15-.08-.2-.36-1.02.08-2.12 0 0 .67-.21 2.2.82.64-.18 1.32-.27 2-.27.68 0 1.36.09 2 .27 1.53-1.04 2.2-.82 2.2-.82.44 1.1.16 1.92.08 2.12.51.56.82 1.27.82 2.15 0 3.07-1.87 3.75-3.65 3.95.29.25.54.73.54 1.48 0 1.07-.01 1.93-.01 2.2 0 .21.15.46.55.38A8.013 8.013 0 0016 8c0-4.42-3.58-8-8-8z"/>
          </svg>
          @yazhoujiucaihezi
        </a>
      </div>
    </header>

    <!-- 主工作区 -->
    <main class="main">
      <RouterView v-slot="{ Component }">
        <Transition name="page-fade" mode="out-in">
          <component :is="Component" :key="route.path" />
        </Transition>
      </RouterView>
    </main>
  </div>
</template>
