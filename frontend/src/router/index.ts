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
          path: 'mock-interview',
          name: 'mock-interview',
          component: () => import('../views/MockInterview.vue'),
          meta: { title: '模拟面试' },
        },
        {
          path: 'parse-progress',
          name: 'parse-progress',
          component: () => import('../views/ParseProgress.vue'),
          meta: { title: '解析进度' },
        },
        {
          path: 'question-bank',
          name: 'question-bank',
          component: () => import('../views/QuestionBank.vue'),
          meta: { title: '独立题库' },
        },
        {
          path: 'workspace',
          redirect: { name: 'question-bank' },
        },
        {
          path: 'questions/:questionId',
          name: 'question-detail',
          component: () => import('../views/QuestionDetail.vue'),
          meta: { title: '题目详情' },
        },
        {
          path: 'report',
          name: 'report',
          component: () => import('../views/Report.vue'),
          meta: { title: '面试报告' },
        },
        {
          path: ':pathMatch(.*)*',
          redirect: { name: 'upload' },
        },
      ],
    },
  ],
})

router.afterEach((to) => {
  document.title = `${String(to.meta.title ?? 'InterviewLens')} - InterviewLens`
})

export default router
