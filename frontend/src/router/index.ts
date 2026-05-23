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
