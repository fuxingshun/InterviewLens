<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowRight,
  Briefcase,
  ChatDotRound,
  Check,
  Delete,
  Document,
  Files,
  FolderOpened,
  MagicStick,
  Tickets,
  UploadFilled,
  User,
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { uploadMaterial } from '../api/material'
import { parseTask } from '../api/parse'
import { createTask } from '../api/task'
import { useTaskStore } from '../stores/taskStore'
import type { TargetRole } from '../types/task'
import { formatFileSize } from '../utils/interviewPrototype'

const router = useRouter()
const taskStore = useTaskStore()
const resumeFile = ref<File | null>(null)
const codeFile = ref<File | null>(null)
const jobPosition = ref('')
const jdText = ref('')
const isSubmitting = ref(false)
const resumeDrag = ref(false)
const codeDrag = ref(false)
const resumeInput = ref<HTMLInputElement>()
const codeInput = ref<HTMLInputElement>()

const canStart = computed(() => Boolean(resumeFile.value) && !isSubmitting.value)

function setDragState(event: DragEvent, target: 'resume' | 'code', active: boolean) {
  event.preventDefault()
  event.stopPropagation()

  if (target === 'resume') {
    resumeDrag.value = active
  } else {
    codeDrag.value = active
  }
}

function handleDrop(event: DragEvent, target: 'resume' | 'code') {
  event.preventDefault()
  event.stopPropagation()

  const file = event.dataTransfer?.files?.[0]
  if (!file) return

  if (target === 'resume') {
    resumeFile.value = file
    resumeDrag.value = false
  } else {
    codeFile.value = file
    codeDrag.value = false
  }
}

function selectFile(event: Event, target: 'resume' | 'code') {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return

  if (target === 'resume') {
    resumeFile.value = file
  } else {
    codeFile.value = file
  }
}

function removeFile(target: 'resume' | 'code') {
  if (target === 'resume') {
    resumeFile.value = null
    if (resumeInput.value) resumeInput.value.value = ''
  } else {
    codeFile.value = null
    if (codeInput.value) codeInput.value.value = ''
  }
}

async function startMockInterview() {
  if (!resumeFile.value || isSubmitting.value) return

  try {
    isSubmitting.value = true
    const task = await createTask({
      taskName: buildTaskName(),
      targetRole: inferTargetRole(jobPosition.value),
    })

    await uploadMaterial(task.id, 'RESUME', resumeFile.value)
    if (codeFile.value) {
      await uploadMaterial(task.id, 'SOURCE_ZIP', codeFile.value)
    }

    await parseTask(task.id)
    taskStore.setCurrentTask(task.id)
    await router.push({
      name: 'mock-interview',
      query: {
        taskId: task.id,
        position: jobPosition.value.trim() || undefined,
      },
    })
  } catch (error) {
    ElMessage.error(resolveUploadError(error))
  } finally {
    isSubmitting.value = false
  }
}

function buildTaskName() {
  const position = jobPosition.value.trim()
  if (position) {
    return `${position} 面试准备`
  }
  return `面试准备 ${new Date().toLocaleString('zh-CN', { hour12: false })}`
}

function inferTargetRole(position: string): TargetRole {
  const normalized = position.toLowerCase()
  if (normalized.includes('agent')) return 'AI_AGENT'
  if (normalized.includes('ai') || normalized.includes('人工智能')) return 'AI_APPLICATION'
  if (normalized.includes('java') || normalized.includes('后端')) return 'JAVA_BACKEND'
  return 'GENERAL'
}

function resolveUploadError(error: unknown) {
  if (typeof error === 'object' && error && 'response' in error) {
    const response = (error as { response?: { data?: { message?: string } } }).response
    if (response?.data?.message) {
      return response.data.message
    }
  }
  return '材料处理失败，请检查文件类型、大小和后端服务状态'
}
</script>

<template>
  <div class="home-shell">
    <header class="app-header">
      <RouterLink class="brand-mark" to="/">
        <span class="brand-symbol">
          <el-icon><MagicStick /></el-icon>
        </span>
        <span>AI Interview Pro</span>
      </RouterLink>

      <div class="header-actions">
        <button class="history-button" type="button">
          <el-icon><Tickets /></el-icon>
          历史记录
        </button>
        <div class="avatar-dot" aria-label="用户">
          <el-icon><User /></el-icon>
        </div>
      </div>
    </header>

    <main class="home-main">
      <section class="upload-screen">
        <div class="hero-copy">
          <h1>准备材料，开启<span>定制化面试</span></h1>
          <p>上传简历和项目源码包后，系统会先完成材料解析，然后直接进入 AI 模拟面试对话。</p>
        </div>

        <div class="upload-card">
          <div class="form-grid">
            <div class="input-column">
              <div class="field-block">
                <label class="field-label">
                  <span>个人简历 <strong>*</strong></span>
                </label>
                <div
                  class="drop-zone"
                  :class="{ 'is-dragging': resumeDrag, 'has-file': resumeFile }"
                  role="button"
                  tabindex="0"
                  @click="!resumeFile && resumeInput?.click()"
                  @keydown.enter="!resumeFile && resumeInput?.click()"
                  @dragenter="setDragState($event, 'resume', true)"
                  @dragover="setDragState($event, 'resume', true)"
                  @dragleave="setDragState($event, 'resume', false)"
                  @drop="handleDrop($event, 'resume')"
                >
                  <input
                    ref="resumeInput"
                    class="hidden-input"
                    type="file"
                    accept=".pdf,.docx,.md,.markdown,.txt"
                    @change="selectFile($event, 'resume')"
                  />

                  <div v-if="resumeFile" class="file-row">
                    <span class="file-icon primary">
                      <el-icon><Document /></el-icon>
                    </span>
                    <span class="file-meta">
                      <span>{{ resumeFile.name }}</span>
                      <small>{{ formatFileSize(resumeFile.size) }}</small>
                    </span>
                    <button class="icon-button danger" type="button" @click.stop="removeFile('resume')">
                      <el-icon><Delete /></el-icon>
                    </button>
                  </div>

                  <template v-else>
                    <span class="upload-orb primary">
                      <el-icon><UploadFilled /></el-icon>
                    </span>
                    <p>点击或拖拽上传简历 (PDF / DOCX / Markdown / TXT)</p>
                  </template>
                </div>
              </div>

              <div class="field-block">
                <label class="field-label">
                  <span>项目源码包</span>
                  <em>可选/加分项</em>
                </label>
                <div
                  class="drop-zone"
                  :class="{ 'is-dragging': codeDrag, 'has-file': codeFile }"
                  role="button"
                  tabindex="0"
                  @click="!codeFile && codeInput?.click()"
                  @keydown.enter="!codeFile && codeInput?.click()"
                  @dragenter="setDragState($event, 'code', true)"
                  @dragover="setDragState($event, 'code', true)"
                  @dragleave="setDragState($event, 'code', false)"
                  @drop="handleDrop($event, 'code')"
                >
                  <input ref="codeInput" class="hidden-input" type="file" accept=".zip" @change="selectFile($event, 'code')" />

                  <div v-if="codeFile" class="file-row">
                    <span class="file-icon blue">
                      <el-icon><FolderOpened /></el-icon>
                    </span>
                    <span class="file-meta">
                      <span>{{ codeFile.name }}</span>
                      <small>{{ formatFileSize(codeFile.size) }}</small>
                    </span>
                    <button class="icon-button danger" type="button" @click.stop="removeFile('code')">
                      <el-icon><Delete /></el-icon>
                    </button>
                  </div>

                  <template v-else>
                    <span class="upload-orb neutral">
                      <el-icon><Files /></el-icon>
                    </span>
                    <p>点击或拖拽上传源码包 (.zip)</p>
                  </template>
                </div>
              </div>
            </div>

            <div class="input-column">
              <div class="field-block">
                <label class="field-label">
                  <span>面试岗位</span>
                  <em>可选</em>
                </label>
                <div class="text-input-wrap">
                  <el-icon><Briefcase /></el-icon>
                  <input v-model="jobPosition" type="text" placeholder="例如：高级前端开发工程师、AI 应用开发工程师..." />
                </div>
              </div>

              <div class="field-block grow-field">
                <label class="field-label">
                  <span>目标岗位 JD (Job Description)</span>
                  <em>可选</em>
                </label>
                <div class="textarea-wrap">
                  <el-icon><ChatDotRound /></el-icon>
                  <textarea
                    v-model="jdText"
                    placeholder="在此粘贴目标岗位描述、要求或职责。后续题目会更贴近目标岗位。"
                  />
                </div>
              </div>
            </div>
          </div>

          <div class="action-bar">
            <p :class="{ ready: canStart }">
              <el-icon v-if="canStart"><Check /></el-icon>
              <span>{{ canStart ? '核心资料已就绪' : '请先上传个人简历以继续' }}</span>
            </p>
            <button class="primary-action" type="button" :disabled="!canStart" @click="startMockInterview">
              {{ isSubmitting ? '准备面试中...' : '开始模拟面试' }}
              <el-icon><ArrowRight /></el-icon>
            </button>
          </div>
        </div>
      </section>
    </main>
  </div>
</template>

<style scoped>
.home-shell {
  min-height: 100vh;
  color: var(--figma-foreground);
  background: var(--figma-background);
}

.app-header {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  height: 60px;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid rgba(0, 0, 0, 0.08);
  background: rgba(255, 255, 255, 0.9);
  padding: 0 24px;
  backdrop-filter: blur(16px);
}

.brand-mark,
.header-actions,
.history-button {
  display: flex;
  align-items: center;
}

.brand-mark {
  gap: 8px;
  color: var(--figma-primary);
  font-size: 18px;
  font-weight: 800;
  letter-spacing: 0;
}

.brand-symbol {
  display: inline-flex;
  font-size: 21px;
}

.header-actions {
  gap: 16px;
}

.history-button {
  border: 0;
  background: transparent;
  cursor: pointer;
  gap: 6px;
  color: var(--figma-muted-foreground);
  font-size: 14px;
  font-weight: 600;
}

.avatar-dot {
  display: grid;
  width: 32px;
  height: 32px;
  place-items: center;
  border: 2px solid #ffffff;
  border-radius: 999px;
  background: linear-gradient(135deg, #030213, #60a5fa);
  color: #ffffff;
  box-shadow: 0 2px 8px rgba(3, 2, 19, 0.14);
}

.home-main {
  min-height: calc(100vh - 60px);
  background: rgba(236, 236, 240, 0.28);
  overflow: hidden;
}

.upload-screen {
  width: min(100%, 1152px);
  margin: 0 auto;
  padding: 38px 24px 64px;
}

.hero-copy {
  margin: 0 auto 32px;
  text-align: center;
}

.hero-copy h1 {
  margin: 0;
  color: #050505;
  font-size: clamp(34px, 5.2vw, 56px);
  font-weight: 800;
  letter-spacing: 0;
  line-height: 1.14;
}

.hero-copy h1 span {
  margin-left: 0.2em;
  background: linear-gradient(90deg, var(--figma-primary), #60a5fa);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.hero-copy p {
  max-width: 720px;
  margin: 15px auto 0;
  color: var(--figma-muted-foreground);
  font-size: 18px;
  line-height: 1.62;
}

.upload-card {
  overflow: hidden;
  width: min(100%, 1024px);
  margin: 0 auto;
  border: 1px solid rgba(0, 0, 0, 0.08);
  border-radius: 18px;
  background: var(--figma-card);
  box-shadow: 0 1px 2px rgba(3, 2, 19, 0.06);
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 32px;
  padding: 32px;
}

.input-column {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 24px;
}

.field-block {
  min-width: 0;
}

.grow-field {
  display: flex;
  flex: 1;
  min-height: 274px;
  flex-direction: column;
}

.field-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
  color: var(--figma-foreground);
  font-size: 14px;
  font-weight: 700;
  line-height: 1.5;
}

.field-label strong {
  color: var(--figma-destructive);
}

.field-label em {
  border-radius: 999px;
  background: var(--figma-muted);
  color: var(--figma-muted-foreground);
  font-size: 11px;
  font-style: normal;
  font-weight: 700;
  padding: 2px 8px;
}

.drop-zone {
  position: relative;
  display: flex;
  height: 128px;
  cursor: pointer;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 8px;
  overflow: hidden;
  border: 2px dashed var(--figma-border);
  border-radius: 14px;
  background: #ffffff;
  transition: border-color 0.2s ease, background 0.2s ease, transform 0.2s ease;
}

.drop-zone:hover {
  background: rgba(233, 235, 239, 0.48);
}

.drop-zone.is-dragging {
  border-color: var(--figma-primary);
  background: rgba(3, 2, 19, 0.04);
  transform: translateY(-1px);
}

.drop-zone.has-file {
  border-color: rgba(3, 2, 19, 0.18);
  background: rgba(3, 2, 19, 0.035);
}

.hidden-input {
  display: none;
}

.upload-orb,
.file-icon,
.icon-button {
  display: grid;
  place-items: center;
}

.upload-orb {
  width: 40px;
  height: 40px;
  border-radius: 999px;
  font-size: 20px;
}

.upload-orb.primary {
  background: rgba(3, 2, 19, 0.08);
  color: var(--figma-primary);
}

.upload-orb.neutral {
  background: var(--figma-muted);
  color: var(--figma-muted-foreground);
}

.drop-zone p {
  margin: 0;
  color: var(--figma-muted-foreground);
  font-size: 14px;
  font-weight: 600;
}

.file-row {
  display: flex;
  width: 100%;
  min-width: 0;
  align-items: center;
  gap: 16px;
  padding: 0 16px;
}

.file-icon {
  width: 48px;
  height: 48px;
  flex: 0 0 auto;
  border-radius: 10px;
  font-size: 25px;
}

.file-icon.primary {
  background: rgba(3, 2, 19, 0.08);
  color: var(--figma-primary);
}

.file-icon.blue {
  background: rgba(59, 130, 246, 0.12);
  color: #3b82f6;
}

.file-meta {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  text-align: left;
}

.file-meta span {
  overflow: hidden;
  color: var(--figma-foreground);
  font-size: 14px;
  font-weight: 700;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-meta small {
  margin-top: 3px;
  color: var(--figma-muted-foreground);
  font-size: 12px;
}

.icon-button {
  width: 32px;
  height: 32px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--figma-muted-foreground);
  cursor: pointer;
}

.icon-button.danger:hover {
  background: rgba(212, 24, 61, 0.08);
  color: var(--figma-destructive);
}

.text-input-wrap,
.textarea-wrap {
  position: relative;
  color: rgba(113, 113, 130, 0.7);
}

.text-input-wrap .el-icon,
.textarea-wrap .el-icon {
  position: absolute;
  left: 16px;
  z-index: 1;
  font-size: 20px;
}

.text-input-wrap .el-icon {
  top: 50%;
  transform: translateY(-50%);
}

.textarea-wrap {
  display: flex;
  flex: 1;
  min-height: 200px;
}

.textarea-wrap .el-icon {
  top: 17px;
}

.text-input-wrap input,
.textarea-wrap textarea {
  width: 100%;
  border: 1px solid var(--figma-border);
  background: var(--figma-card);
  color: var(--figma-foreground);
  font: inherit;
  font-size: 14px;
  outline: none;
  transition: border-color 0.2s ease, background 0.2s ease, box-shadow 0.2s ease;
}

.text-input-wrap input {
  height: 56px;
  border-radius: 14px;
  padding: 0 16px 0 48px;
}

.textarea-wrap textarea {
  min-height: 200px;
  resize: none;
  border-radius: 14px;
  line-height: 1.6;
  padding: 15px 16px 15px 48px;
}

.text-input-wrap input:focus,
.textarea-wrap textarea:focus {
  border-color: var(--figma-primary);
  background: #ffffff;
  box-shadow: 0 0 0 4px rgba(3, 2, 19, 0.08);
}

.text-input-wrap input::placeholder,
.textarea-wrap textarea::placeholder {
  color: rgba(113, 113, 130, 0.66);
}

.action-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  border-top: 1px solid rgba(0, 0, 0, 0.08);
  background: rgba(236, 236, 240, 0.44);
  padding: 16px 32px;
}

.action-bar p {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0;
  color: var(--figma-muted-foreground);
  font-size: 14px;
}

.action-bar p.ready .el-icon {
  color: #22c55e;
}

.primary-action {
  display: flex;
  min-width: 168px;
  align-items: center;
  justify-content: center;
  gap: 8px;
  border: 0;
  border-radius: 999px;
  background: var(--figma-primary);
  color: var(--figma-primary-foreground);
  cursor: pointer;
  font-size: 14px;
  font-weight: 700;
  padding: 12px 40px;
  box-shadow: 0 1px 2px rgba(3, 2, 19, 0.12);
}

.primary-action:disabled {
  background: var(--figma-muted);
  color: var(--figma-muted-foreground);
  cursor: not-allowed;
}

@media (max-width: 900px) {
  .form-grid {
    grid-template-columns: 1fr;
  }

  .hero-copy h1 {
    font-size: 38px;
  }
}

@media (max-width: 640px) {
  .app-header {
    height: auto;
    min-height: 64px;
    align-items: flex-start;
    flex-direction: column;
    gap: 12px;
    padding: 16px;
  }

  .header-actions {
    width: 100%;
    justify-content: space-between;
  }

  .upload-screen {
    padding: 28px 16px 40px;
  }

  .hero-copy h1 {
    font-size: 32px;
  }

  .hero-copy p {
    font-size: 16px;
  }

  .form-grid,
  .action-bar {
    padding: 20px;
  }

  .action-bar {
    align-items: stretch;
    flex-direction: column;
  }

  .primary-action {
    width: 100%;
  }
}
</style>
