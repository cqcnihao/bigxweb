import { createRouter, createWebHashHistory } from 'vue-router'

export default createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', redirect: '/models' },
    { path: '/models', component: () => import('../views/ModelDesigner.vue'), meta: { title: '流程设计器' } },
    { path: '/forms', component: () => import('../views/FormDesigner.vue'), meta: { title: '表单设计' } },
    { path: '/approval', component: () => import('../views/ApprovalCenter.vue'), meta: { title: '审批中心' } },
    { path: '/events', component: () => import('../views/EventMonitor.vue'), meta: { title: '事件监控' } }
  ]
})
