import { createRouter, createWebHistory } from 'vue-router'
import AppLayout from '../layouts/AppLayout.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: AppLayout,
      children: [
        {
          path: '',
          name: 'upload',
          component: () => import('../views/UploadCenter.vue'),
          meta: { title: 'AI Interview Pro' },
        },
        {
          path: 'parse-progress',
          name: 'parse-progress',
          component: () => import('../views/ParseProgress.vue'),
          meta: { title: '解析进度' },
        },
        {
          path: 'workspace',
          name: 'workspace',
          component: () => import('../views/Workspace.vue'),
          meta: { title: '准备工作台' },
        },
        {
          path: 'questions/:id',
          name: 'question-detail',
          component: () => import('../views/QuestionDetail.vue'),
          meta: { title: '题目详情' },
        },
        {
          path: 'mock-interview',
          name: 'mock-interview',
          component: () => import('../views/MockInterview.vue'),
          meta: { title: '逐题模拟' },
        },
        {
          path: 'report',
          name: 'report',
          component: () => import('../views/Report.vue'),
          meta: { title: '准备报告' },
        },
        {
          path: 'settings',
          name: 'settings',
          component: () => import('../views/Settings.vue'),
          meta: { title: '系统设置' },
        },
      ],
    },
  ],
})

router.afterEach((to) => {
  document.title = `${String(to.meta.title ?? 'InterviewLens')} - InterviewLens`
})

export default router
