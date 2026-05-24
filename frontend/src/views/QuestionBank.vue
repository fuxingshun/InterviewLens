<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  ChatLineRound,
  Clock,
  MagicStick,
  Tickets,
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { generateQuestionBank, getQuestionBank } from '../api/question'
import { getTask } from '../api/task'
import type { QuestionBankGroup } from '../types/question'
import type { InterviewTask } from '../types/task'

const route = useRoute()
const router = useRouter()
const taskId = computed(() => String(route.query.taskId ?? ''))

const task = ref<InterviewTask | null>(null)
const groups = ref<QuestionBankGroup[]>([])
const isLoading = ref(false)
const isGenerating = ref(false)
const isLongRunning = ref(false)
let longRunningTimer: number | undefined

const totalQuestionCount = computed(() => groups.value.reduce((sum, group) => sum + group.items.length, 0))
const questionItems = computed(() => groups.value.flatMap((group) => group.items))
const generateButtonText = computed(() => {
  if (isGenerating.value) return '生成中...'
  return totalQuestionCount.value ? '继续生成 3 道' : '生成独立题库'
})

onMounted(async () => {
  if (!taskId.value) {
    ElMessage.error('缺少任务 ID')
    await router.replace({ name: 'upload' })
    return
  }
  await loadQuestionBank()
})

onUnmounted(() => clearLongRunningTimer())

async function loadQuestionBank() {
  isLoading.value = true
  try {
    const [taskData, bankData] = await Promise.all([getTask(taskId.value), getQuestionBank(taskId.value)])
    task.value = taskData
    groups.value = bankData
  } catch (error) {
    ElMessage.error(resolveError(error, '题库读取失败'))
  } finally {
    isLoading.value = false
  }
}

async function handleGenerateQuestionBank() {
  if (!taskId.value || isGenerating.value) return
  isGenerating.value = true
  isLongRunning.value = false
  clearLongRunningTimer()
  longRunningTimer = window.setTimeout(() => {
    isLongRunning.value = true
  }, 20000)
  const hadQuestions = totalQuestionCount.value > 0
  try {
    groups.value = await generateQuestionBank(taskId.value, { count: 3 })
    ElMessage.success(hadQuestions ? '已追加题目和答案' : '独立题库已生成')
  } catch (error) {
    ElMessage.error(resolveError(error, '题库生成失败'))
  } finally {
    isGenerating.value = false
    isLongRunning.value = false
    clearLongRunningTimer()
  }
}

async function enterMockInterview() {
  if (isGenerating.value) return
  await router.push({ name: 'mock-interview', query: { taskId: taskId.value, position: task.value?.taskName } })
}

function clearLongRunningTimer() {
  if (longRunningTimer) {
    window.clearTimeout(longRunningTimer)
    longRunningTimer = undefined
  }
}

function resolveError(error: unknown, fallback: string) {
  if (typeof error === 'object' && error && 'response' in error) {
    const response = (error as { response?: { data?: { message?: string } } }).response
    if (response?.data?.message) return response.data.message
  }
  return fallback
}
</script>

<template>
  <div class="bank-shell">
    <header class="bank-header">
      <RouterLink class="brand-mark" to="/">
        <span class="brand-symbol"><el-icon><Tickets /></el-icon></span>
        <span>InterviewLens</span>
      </RouterLink>
      <div class="header-actions">
        <button class="ghost-action" type="button" @click="router.push({ name: 'parse-progress', query: { taskId } })">
          <el-icon><ArrowLeft /></el-icon>
          解析结果
        </button>
        <button class="primary-action" type="button" :disabled="isGenerating" @click="enterMockInterview">
          <el-icon><ChatLineRound /></el-icon>
          模拟面试
        </button>
      </div>
    </header>

    <main class="bank-main">
      <section class="bank-hero">
        <div>
          <p class="eyebrow">独立题库</p>
          <h1>{{ task?.taskName ?? '面试复习题库' }}</h1>
          <p>按简历顺序生成问题和参考答案，用于独立复习；模拟面试是平级入口，不依赖本页作为前置流程。</p>
        </div>
        <button class="generate-action" type="button" :disabled="isGenerating" @click="handleGenerateQuestionBank">
          <el-icon><MagicStick /></el-icon>
          {{ generateButtonText }}
        </button>
      </section>

      <section v-if="isGenerating" class="generation-status" aria-live="polite">
        <span class="status-icon"><el-icon><Clock /></el-icon></span>
        <div>
          <strong>正在生成独立题库</strong>
          <p v-if="!isLongRunning">正在生成题目并同步生成参考答案，通常需要 30 秒到 2 分钟。</p>
          <p v-else>模型仍在生成中，请不要刷新页面。材料越长、答案越完整，等待时间会越久。</p>
        </div>
      </section>

      <section v-if="isLoading" class="empty-state">正在读取独立题库...</section>
      <section v-else-if="!groups.length" class="empty-state">
        <strong>还没有独立题库</strong>
        <span>点击“生成独立题库”后，会同步生成题目和参考答案。</span>
      </section>

      <section v-else class="bank-document">
        <article class="bank-group">
          <div v-for="(item, index) in questionItems" :key="item.question.id" class="qa-block">
            <h2>问题 {{ index + 1 }}：{{ item.question.questionText }}</h2>
            <div class="answer-block">
              <strong class="answer-label">参考答案：</strong>
              <div v-if="item.answer" class="answer-body">
                <p>{{ item.answer.directAnswer }}</p>
              </div>
              <p v-else class="missing-answer">答案尚未生成，可再次点击继续生成补齐。</p>
            </div>
          </div>
        </article>
      </section>
    </main>
  </div>
</template>

<style scoped>
.bank-shell {
  min-height: 100vh;
  background: #f7f8fa;
  color: var(--figma-foreground);
}

.bank-header,
.brand-mark,
.header-actions,
.ghost-action,
.primary-action,
.generate-action {
  display: flex;
  align-items: center;
}

.bank-header {
  position: sticky;
  top: 0;
  z-index: 10;
  height: 64px;
  justify-content: space-between;
  border-bottom: 1px solid var(--figma-border);
  background: rgba(255, 255, 255, 0.92);
  padding: 0 24px;
  backdrop-filter: blur(14px);
}

.brand-mark {
  gap: 8px;
  font-size: 18px;
  font-weight: 850;
}

.brand-symbol {
  display: inline-flex;
  color: #0f766e;
  font-size: 22px;
}

.header-actions {
  gap: 10px;
}

button {
  font: inherit;
}

.ghost-action,
.primary-action,
.generate-action {
  gap: 8px;
  border: 0;
  border-radius: 999px;
  cursor: pointer;
  font-weight: 750;
}

.ghost-action {
  background: transparent;
  color: var(--figma-muted-foreground);
  padding: 9px 12px;
}

.primary-action,
.generate-action {
  background: var(--figma-primary);
  color: var(--figma-primary-foreground);
  padding: 10px 16px;
}

.primary-action:disabled,
.generate-action:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

.bank-main {
  width: min(1040px, 100%);
  margin: 0 auto;
  padding: 28px 24px 56px;
}

.bank-hero {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 24px;
  align-items: end;
  border-bottom: 1px solid rgba(0, 0, 0, 0.08);
  padding: 18px 0 28px;
}

.eyebrow {
  margin: 0 0 8px;
  color: #0f766e;
  font-size: 13px;
  font-weight: 850;
}

.bank-hero h1 {
  margin: 0;
  font-size: clamp(30px, 4vw, 44px);
  line-height: 1.16;
}

.bank-hero p {
  max-width: 760px;
  margin: 10px 0 0;
  color: var(--figma-muted-foreground);
}

.generation-status {
  display: grid;
  grid-template-columns: 44px minmax(0, 1fr);
  gap: 14px;
  align-items: center;
  border: 1px solid #99f6e4;
  border-radius: 8px;
  background: #f0fdfa;
  color: #134e4a;
  margin: 22px 0;
  padding: 16px;
}

.status-icon {
  display: grid;
  width: 44px;
  height: 44px;
  place-items: center;
  border-radius: 8px;
  background: #ccfbf1;
  color: #0f766e;
  font-size: 24px;
}

.status-icon .el-icon {
  animation: status-pulse 1.3s ease-in-out infinite;
}

.generation-status strong {
  display: block;
  margin-bottom: 4px;
  font-size: 16px;
}

.generation-status p {
  margin: 0;
  color: #0f766e;
  line-height: 1.6;
}

@keyframes status-pulse {
  0%,
  100% {
    opacity: 0.5;
    transform: scale(0.96);
  }
  50% {
    opacity: 1;
    transform: scale(1.04);
  }
}

.bank-document {
  border: 1px solid var(--figma-border);
  border-radius: 8px;
  background: #ffffff;
  padding: 24px;
}

.qa-block {
  border-bottom: 1px solid rgba(0, 0, 0, 0.22);
  padding: 0 0 18px;
}

.qa-block + .qa-block {
  margin-top: 18px;
}

.qa-block h2 {
  margin: 0 0 12px;
  font-size: 15px;
  line-height: 1.65;
}

.answer-label,
.answer-body strong {
  display: block;
  margin: 0 0 8px;
  color: #4b5563;
}

.answer-body p,
.missing-answer {
  margin: 0 0 12px;
  color: #374151;
  line-height: 1.8;
  white-space: pre-wrap;
}

.missing-answer {
  color: var(--figma-muted-foreground);
}

.empty-state {
  display: flex;
  min-height: 300px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 8px;
  border: 1px solid var(--figma-border);
  border-radius: 8px;
  background: #ffffff;
  color: var(--figma-muted-foreground);
  padding: 32px;
  text-align: center;
}

.empty-state strong {
  color: var(--figma-foreground);
  font-size: 18px;
}

@media (max-width: 840px) {
  .bank-hero {
    grid-template-columns: 1fr;
  }

  .bank-header {
    height: auto;
    align-items: stretch;
    flex-direction: column;
    gap: 10px;
    padding: 12px 18px;
  }

  .header-actions {
    justify-content: space-between;
  }
}
</style>
