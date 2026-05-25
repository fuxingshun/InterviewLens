<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  ChatLineRound,
  Download,
  Loading,
  MagicStick,
  Tickets,
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import {
  openQuestionBankGenerationStream,
  questionBankMarkdownDownloadUrl,
  startQuestionBankGeneration,
} from '../api/question'
import { getTask } from '../api/task'
import type { QuestionBankGenerationEvent } from '../types/question'
import type { InterviewTask } from '../types/task'

const route = useRoute()
const router = useRouter()
const taskId = computed(() => String(route.query.taskId ?? ''))

const task = ref<InterviewTask | null>(null)
const isLoading = ref(false)
const isGenerating = ref(false)
const isLongRunning = ref(false)
const generationProgress = ref(0)
const generationMessage = ref('')
const downloadUrl = ref('')
const downloadFileName = ref('')
let longRunningTimer: number | undefined
let generationSource: EventSource | undefined
let currentJobId = ''

onMounted(async () => {
  if (!taskId.value) {
    ElMessage.error('缺少任务 ID')
    await router.replace({ name: 'upload' })
    return
  }
  await loadTask()
})

onUnmounted(() => {
  clearLongRunningTimer()
  closeGenerationSource()
})

async function loadTask() {
  isLoading.value = true
  try {
    task.value = await getTask(taskId.value)
  } catch (error) {
    ElMessage.error(resolveError(error, '任务读取失败'))
  } finally {
    isLoading.value = false
  }
}

async function handleGenerateQuestionBank() {
  if (!taskId.value || isGenerating.value) return
  isGenerating.value = true
  isLongRunning.value = false
  generationProgress.value = 1
  generationMessage.value = 'Markdown 题库生成任务启动中...'
  downloadUrl.value = ''
  downloadFileName.value = ''
  currentJobId = ''
  clearLongRunningTimer()
  closeGenerationSource()
  longRunningTimer = window.setTimeout(() => {
    isLongRunning.value = true
  }, 20000)

  try {
    const job = await startQuestionBankGeneration(taskId.value, { count: 15 })
    currentJobId = job.jobId
    generationSource = openQuestionBankGenerationStream(taskId.value, job.jobId)
    generationSource.addEventListener('progress', (message) => {
      handleGenerationEvent(message as MessageEvent<string>)
    })
    generationSource.onerror = () => {
      if (!isGenerating.value) return
      ElMessage.error('题库生成连接中断，请重新生成或稍后重试')
      finishGeneration()
    }
  } catch (error) {
    ElMessage.error(resolveError(error, '题库生成失败'))
    finishGeneration()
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

function closeGenerationSource() {
  if (generationSource) {
    generationSource.close()
    generationSource = undefined
  }
}

function handleGenerationEvent(message: MessageEvent<string>) {
  const event = JSON.parse(message.data) as QuestionBankGenerationEvent
  generationProgress.value = event.progress
  generationMessage.value = event.message

  if (event.status === 'COMPLETED') {
    const jobId = event.jobId || currentJobId
    downloadUrl.value = questionBankMarkdownDownloadUrl(taskId.value, jobId)
    downloadFileName.value = event.fileName || 'interview-question-bank.md'
    ElMessage.success('Markdown 题库已生成')
    finishGeneration()
  }
  if (event.status === 'FAILED') {
    ElMessage.error(event.message || '题库生成失败')
    finishGeneration()
  }
}

function finishGeneration() {
  isGenerating.value = false
  isLongRunning.value = false
  clearLongRunningTimer()
  closeGenerationSource()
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
          <p class="eyebrow">Markdown 题库</p>
          <h1>{{ task?.taskName ?? '面试问题与参考答案' }}</h1>
          <p>一次生成 15 道针对简历和项目源码的面试问题与参考答案，完成后下载 Markdown 文件。</p>
        </div>
        <button class="generate-action" type="button" :disabled="isGenerating || isLoading" @click="handleGenerateQuestionBank">
          <el-icon><MagicStick /></el-icon>
          {{ isGenerating ? '生成中...' : '生成题库文件' }}
        </button>
      </section>

      <section class="generator-panel" aria-live="polite">
        <div class="loader-zone" :class="{ active: isGenerating, done: downloadUrl }">
          <span class="loader-ring">
            <el-icon v-if="isGenerating"><Loading /></el-icon>
            <el-icon v-else-if="downloadUrl"><Download /></el-icon>
            <el-icon v-else><MagicStick /></el-icon>
          </span>
          <div>
            <strong v-if="isGenerating">正在生成 Markdown 题库</strong>
            <strong v-else-if="downloadUrl">题库文件已生成</strong>
            <strong v-else>等待生成</strong>
            <p v-if="isGenerating">{{ generationMessage || '正在生成问题和参考答案。' }}</p>
            <p v-else-if="downloadUrl">{{ downloadFileName }}</p>
            <p v-else>点击生成后，页面只保留下载入口，不在网站内展示题目和答案。</p>
          </div>
        </div>

        <el-progress v-if="isGenerating" :percentage="generationProgress" />
        <p v-if="isGenerating && isLongRunning" class="muted-line">模型仍在生成中，请不要刷新页面。</p>

        <div class="download-actions">
          <a
            v-if="downloadUrl"
            class="download-action"
            :href="downloadUrl"
            :download="downloadFileName"
          >
            <el-icon><Download /></el-icon>
            下载 Markdown
          </a>
        </div>
      </section>

      <section v-if="isLoading" class="empty-state">正在读取任务...</section>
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
.generate-action,
.download-action {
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
.generate-action,
.download-action {
  gap: 8px;
  border: 0;
  border-radius: 8px;
  cursor: pointer;
  font-weight: 750;
  text-decoration: none;
}

.ghost-action {
  background: transparent;
  color: var(--figma-muted-foreground);
  padding: 9px 12px;
}

.primary-action,
.generate-action,
.download-action {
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
  width: min(960px, 100%);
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
  max-width: 680px;
  margin: 10px 0 0;
  color: var(--figma-muted-foreground);
}

.generator-panel {
  border: 1px solid var(--figma-border);
  border-radius: 8px;
  background: #ffffff;
  margin-top: 24px;
  padding: 22px;
}

.loader-zone {
  display: grid;
  grid-template-columns: 56px minmax(0, 1fr);
  gap: 16px;
  align-items: center;
}

.loader-ring {
  display: grid;
  width: 56px;
  height: 56px;
  place-items: center;
  border: 2px solid #d1d5db;
  border-radius: 999px;
  color: #0f766e;
  font-size: 24px;
}

.loader-zone.active .loader-ring {
  border-color: #99f6e4;
  border-top-color: #0f766e;
  animation: spin 1s linear infinite;
}

.loader-zone.done .loader-ring {
  border-color: #0f766e;
  background: #f0fdfa;
}

.loader-zone strong {
  display: block;
  font-size: 17px;
  margin-bottom: 4px;
}

.loader-zone p,
.muted-line {
  margin: 0;
  color: var(--figma-muted-foreground);
  line-height: 1.7;
}

.generator-panel :deep(.el-progress) {
  margin-top: 16px;
}

.muted-line {
  margin-top: 8px;
}

.download-actions {
  display: flex;
  justify-content: flex-start;
  margin-top: 18px;
}

.empty-state {
  display: flex;
  min-height: 180px;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--figma-border);
  border-radius: 8px;
  background: #ffffff;
  color: var(--figma-muted-foreground);
  margin-top: 20px;
  padding: 32px;
  text-align: center;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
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
