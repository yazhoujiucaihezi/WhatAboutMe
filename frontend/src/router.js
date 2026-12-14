import { createRouter, createWebHistory } from 'vue-router'

// 页面全部懒加载，首屏只加载布局
const routes = [
  { path: '/', redirect: '/notices' },
  {
    path: '/notices',
    name: 'notices',
    component: () => import('./views/NoticesView.vue'),
    meta: { title: '通知库' }
  },
  {
    path: '/tasks',
    name: 'tasks',
    component: () => import('./views/TasksView.vue'),
    meta: { title: '研判工作台' }
  },
  {
    path: '/tasks/:taskId/steps',
    name: 'steps',
    component: () => import('./views/StepsView.vue'),
    meta: { title: '推理回放' }
  },
  {
    path: '/eval',
    name: 'eval',
    component: () => import('./views/EvalView.vue'),
    meta: { title: '离线评测' }
  },
  {
    path: '/knowledge',
    name: 'knowledge',
    component: () => import('./views/KnowledgeView.vue'),
    meta: { title: '校规知识库' }
  },
  { path: '/:pathMatch(.*)*', redirect: '/notices' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 关我咩事` : '关我咩事'
})

export default router
