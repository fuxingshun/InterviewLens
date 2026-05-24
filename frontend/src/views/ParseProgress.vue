<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowRight,
  ChatLineRound,
  CircleCloseFilled,
  Clock,
  Document,
  FolderOpened,
  RefreshRight,
  Tickets,
  WarningFilled,
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { listMaterials } from '../api/material'
import { getParseProgress, getParseResult, parseTask } from '../api/parse'
import { getTask } from '../api/task'
import type { MaterialFile } from '../types/material'
import type { TaskParseResult, TaskProgress } from '../types/parse'
import type { InterviewTask } from '../types/task'
import { formatFileSize } from '../utils/interviewPrototype'

const route = useRoute()
const router = useRouter()
const taskId = computed(() => String(route.query.taskId ?? ''))

const task = ref<InterviewTask | null>(null)
const progress = ref<TaskProgress | null>(null)
const parseResult = ref<TaskParseResult | null>(null)
const materials = ref<MaterialFile[]>([])
const isLoading = ref(false)
const isRetrying = ref(false)
let pollTimer: number | undefined

const isReady = computed(() => progress.value?.status === 'READY')
const isFailed = computed(() => progress.value?.status === 'FAILED')
const progressPercent = computed(() => Math.max(0, Math.min(100, progress.value?.progress ?? task.value?.progress ?? 0)))

onMounted(async () => {
  if (!taskId.value) {
    ElMessage.error('缺少任务 ID')
    await router.replace({ name: 'upload' })
    return
  }
  await loadSnapshot()
  startPolling()
})

onUnmounted(() => stopPolling())

async function loadSnapshot() {
  isLoading.value = true
  try {
    const [taskData, materialData, progressData] = await Promise.all([
      getTask(taskId.value),
      listMaterials(taskId.value),
      getParseProgress(taskId.value),
    ])
    task.value = taskData
    materials.value = materialData
    progress.value = progressData
    if (progressData.status === 'READY') {
      await loadParseResult()
    }
  } catch (error) {
    ElMessage.error(resolveError(error))
  } finally {
    isLoading.value = false
  }
}

function startPolling() {
  stopPolling()
  pollTimer = window.setInterval(async () => {
    try {
      const data = await getParseProgress(taskId.value)
      progress.value = data
      if (data.status === 'READY') {
        stopPolling()
        await loadParseResult()
      }
      if (data.status === 'FAILED') {
        stopPolling()
      }
    } catch (error) {
      stopPolling()
      ElMessage.error(resolveError(error))
    }
  }, 1500)
}

function stopPolling() {
  if (pollTimer) {
    window.clearInterval(pollTimer)
    pollTimer = undefined
  }
}

async function loadParseResult() {
  parseResult.value = await getParseResult(taskId.value)
}

async function retryParse() {
  if (!taskId.value || isRetrying.value) return
  isRetrying.value = true
  try {
    progress.value = await parseTask(taskId.value)
    parseResult.value = null
    startPolling()
  } catch (error) {
    ElMessage.error(resolveError(error))
  } finally {
    isRetrying.value = false
  }
}

async function enterQuestionBank() {
  await router.push({
    name: 'question-bank',
    query: {
      taskId: taskId.value,
    },
  })
}

async function enterMockInterview() {
  await router.push({
    name: 'mock-interview',
    query: {
      taskId: taskId.value,
      position: task.value?.taskName,
    },
  })
}

function materialLabel(fileType: string) {
  if (fileType === 'RESUME') return '简历'
  if (fileType === 'SOURCE_ZIP') return '源码包'
  if (fileType === 'JD') return 'JD'
  return fileType
}

function resolveError(error: unknown) {
  if (typeof error === 'object' && error && 'response' in error) {
    const response = (error as { response?: { data?: { message?: string } } }).response
    if (response?.data?.message) {
      return response.data.message
    }
  }
  return '解析任务状态读取失败'
}
</script>

<template>
  <div class="parse-shell">
    <header class="parse-header">
      <RouterLink class="brand-mark" to="/">
        <span class="brand-symbol"><el-icon><Tickets /></el-icon></span>
        <span>InterviewLens</span>
      </RouterLink>
      <button class="ghost-action" type="button" @click="router.push({ name: 'upload' })">
        返回上传
      </button>
    </header>

    <main class="parse-main">
      <section class="status-band">
        <div>
          <p class="eyebrow">材料解析</p>
          <h1>{{ task?.taskName ?? '面试准备任务' }}</h1>
          <p>{{ progress?.message ?? '正在读取任务状态' }}</p>
        </div>

        <div class="progress-panel">
          <div class="progress-head">
            <span>{{ progressPercent }}%</span>
            <strong>{{ progress?.stage ?? 'INITIALIZING' }}</strong>
          </div>
          <el-progress :percentage="progressPercent" :status="isFailed ? 'exception' : isReady ? 'success' : undefined" />
          <p v-if="isFailed" class="error-line">
            <el-icon><CircleCloseFilled /></el-icon>
            {{ progress?.errorMessage || '解析失败，请重试' }}
          </p>
        </div>
      </section>

      <section class="content-grid">
        <aside class="materials-panel">
          <h2>上传材料</h2>
          <div v-if="materials.length" class="material-list">
            <div v-for="material in materials" :key="material.id" class="material-row">
              <span class="material-icon" :class="material.fileType.toLowerCase()">
                <el-icon>
                  <Document v-if="material.fileType !== 'SOURCE_ZIP'" />
                  <FolderOpened v-else />
                </el-icon>
              </span>
              <span class="material-meta">
                <strong>{{ materialLabel(material.fileType) }}</strong>
                <small>{{ material.originalName }} · {{ formatFileSize(material.fileSize) }}</small>
              </span>
              <em :class="material.parseStatus.toLowerCase()">{{ material.parseStatus }}</em>
            </div>
          </div>
          <el-skeleton v-else :rows="4" animated />
        </aside>

        <section class="preview-panel">
          <div class="preview-toolbar">
            <div>
              <h2>解析结果预览</h2>
              <p v-if="!isReady">完成后可检查简历文本、源码摘要、JD 摘要和风险提示。</p>
              <p v-else>结果已落库，后续题库和模拟面试会优先使用这些材料。</p>
            </div>
            <div class="toolbar-actions">
              <button v-if="isFailed" class="secondary-action" type="button" :disabled="isRetrying" @click="retryParse">
                <el-icon><RefreshRight /></el-icon>
                重试解析
              </button>
              <button class="secondary-action" type="button" :disabled="!isReady" @click="enterMockInterview">
                <el-icon><ChatLineRound /></el-icon>
                进入模拟面试
              </button>
              <button class="primary-action" type="button" :disabled="!isReady" @click="enterQuestionBank">
                生成独立题库
                <el-icon><ArrowRight /></el-icon>
              </button>
            </div>
          </div>

          <div v-if="isLoading || (!parseResult && !isFailed)" class="waiting-state">
            <el-icon><Clock /></el-icon>
            <span>解析任务运行中</span>
          </div>

          <div v-else-if="parseResult" class="result-stack">
            <article class="result-section">
              <h3>简历文本</h3>
              <pre>{{ parseResult.resume.rawText }}</pre>
            </article>

            <article v-if="parseResult.jd" class="result-section">
              <h3>JD 摘要</h3>
              <p>{{ parseResult.jd.summary || parseResult.jd.rawText }}</p>
            </article>

            <article v-if="parseResult.sourcePackages.length" class="result-section">
              <h3>源码摘要</h3>
              <div v-for="sourcePackage in parseResult.sourcePackages" :key="sourcePackage.materialFileId" class="source-block">
                <strong>{{ sourcePackage.projectName }}</strong>
                <p>纳入 {{ sourcePackage.includedFileCount }} 个文件，跳过 {{ sourcePackage.skippedFileCount }} 个文件。</p>
                <small>{{ sourcePackage.directoryEntries.join(' / ') }}</small>
                <div v-if="sourcePackage.riskItems.length" class="risk-list">
                  <span v-for="risk in sourcePackage.riskItems" :key="risk">
                    <el-icon><WarningFilled /></el-icon>
                    {{ risk }}
                  </span>
                </div>
              </div>
            </article>
          </div>
        </section>
      </section>
    </main>
  </div>
</template>

<style scoped>
.parse-shell {
  min-height: 100vh;
  background: #f7f8fa;
  color: var(--figma-foreground);
}

.parse-header {
  position: sticky;
  top: 0;
  z-index: 10;
  display: flex;
  height: 64px;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid var(--figma-border);
  background: rgba(255, 255, 255, 0.9);
  padding: 0 24px;
  backdrop-filter: blur(14px);
}

.brand-mark,
.ghost-action,
.primary-action,
.secondary-action {
  display: inline-flex;
  align-items: center;
}

.brand-mark {
  gap: 8px;
  font-size: 18px;
  font-weight: 800;
}

.brand-symbol {
  display: inline-flex;
  color: var(--figma-primary);
  font-size: 22px;
}

.ghost-action,
.primary-action,
.secondary-action {
  cursor: pointer;
  justify-content: center;
  border: 0;
  font-weight: 700;
}

.ghost-action {
  background: transparent;
  color: var(--figma-muted-foreground);
}

.parse-main {
  width: min(1180px, 100%);
  margin: 0 auto;
  padding: 28px 24px 56px;
}

.status-band {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(320px, 420px);
  gap: 24px;
  align-items: end;
  border-bottom: 1px solid rgba(0, 0, 0, 0.08);
  padding: 18px 0 28px;
}

.eyebrow {
  margin: 0 0 8px;
  color: #2563eb;
  font-size: 13px;
  font-weight: 800;
}

.status-band h1 {
  margin: 0;
  font-size: clamp(30px, 4vw, 44px);
  line-height: 1.16;
}

.status-band p {
  margin: 10px 0 0;
  color: var(--figma-muted-foreground);
}

.progress-panel,
.materials-panel,
.preview-panel {
  border: 1px solid var(--figma-border);
  border-radius: 8px;
  background: #ffffff;
}

.progress-panel {
  padding: 18px;
}

.progress-head,
.preview-toolbar,
.toolbar-actions,
.material-row {
  display: flex;
  align-items: center;
}

.progress-head {
  justify-content: space-between;
  margin-bottom: 10px;
}

.progress-head span {
  font-size: 28px;
  font-weight: 850;
}

.progress-head strong {
  color: var(--figma-muted-foreground);
  font-size: 12px;
}

.error-line {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--figma-destructive);
}

.content-grid {
  display: grid;
  grid-template-columns: 360px minmax(0, 1fr);
  gap: 24px;
  margin-top: 24px;
}

.materials-panel,
.preview-panel {
  padding: 20px;
}

.materials-panel h2,
.preview-toolbar h2 {
  margin: 0;
  font-size: 18px;
}

.material-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-top: 18px;
}

.material-row {
  gap: 12px;
  min-width: 0;
  border-bottom: 1px solid rgba(0, 0, 0, 0.06);
  padding-bottom: 12px;
}

.material-icon {
  display: grid;
  width: 38px;
  height: 38px;
  flex: 0 0 auto;
  place-items: center;
  border-radius: 8px;
  background: #eef2ff;
  color: #2563eb;
}

.material-icon.source_zip {
  background: #ecfdf5;
  color: #059669;
}

.material-meta {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
}

.material-meta small {
  overflow: hidden;
  margin-top: 2px;
  color: var(--figma-muted-foreground);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.material-row em {
  border-radius: 999px;
  background: var(--figma-muted);
  color: var(--figma-muted-foreground);
  font-size: 11px;
  font-style: normal;
  font-weight: 800;
  padding: 3px 8px;
}

.material-row em.completed {
  background: #dcfce7;
  color: #15803d;
}

.material-row em.failed {
  background: #fee2e2;
  color: #b91c1c;
}

.preview-toolbar {
  justify-content: space-between;
  gap: 18px;
  border-bottom: 1px solid rgba(0, 0, 0, 0.08);
  padding-bottom: 16px;
}

.preview-toolbar p {
  margin: 6px 0 0;
  color: var(--figma-muted-foreground);
  font-size: 14px;
}

.toolbar-actions {
  gap: 10px;
}

.primary-action,
.secondary-action {
  gap: 8px;
  border-radius: 999px;
  padding: 10px 18px;
}

.primary-action {
  background: var(--figma-primary);
  color: var(--figma-primary-foreground);
}

.secondary-action {
  background: var(--figma-muted);
  color: var(--figma-foreground);
}

.primary-action:disabled,
.secondary-action:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

.waiting-state {
  display: flex;
  min-height: 320px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 12px;
  color: var(--figma-muted-foreground);
  font-weight: 700;
}

.waiting-state .el-icon {
  font-size: 32px;
}

.result-stack {
  display: flex;
  flex-direction: column;
  gap: 18px;
  margin-top: 18px;
}

.result-section h3 {
  margin: 0 0 10px;
  font-size: 15px;
}

.result-section p,
.result-section pre,
.source-block {
  margin: 0;
  border: 1px solid rgba(0, 0, 0, 0.08);
  border-radius: 8px;
  background: #fafafa;
  padding: 14px;
}

.result-section pre {
  max-height: 360px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-word;
  font: 13px/1.65 "JetBrains Mono", "Consolas", "Microsoft YaHei", monospace;
}

.source-block p {
  border: 0;
  background: transparent;
  padding: 8px 0 4px;
}

.source-block small {
  color: var(--figma-muted-foreground);
  line-height: 1.5;
}

.risk-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-top: 12px;
}

.risk-list span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #b45309;
  font-size: 13px;
}

@media (max-width: 920px) {
  .status-band,
  .content-grid {
    grid-template-columns: 1fr;
  }

  .preview-toolbar,
  .toolbar-actions {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>
