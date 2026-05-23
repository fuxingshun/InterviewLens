<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowLeft,
  ArrowRight,
  Briefcase,
  ChatDotRound,
  Check,
  Clock,
  Delete,
  Document,
  Files,
  FolderOpened,
  MagicStick,
  Position,
  Stopwatch,
  SwitchButton,
  Tickets,
  UploadFilled,
  User,
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { uploadMaterial } from '../api/material'
import { createTask } from '../api/task'
import { useTaskStore } from '../stores/taskStore'
import type { TargetRole } from '../types/task'
import { formatFileSize, formatInterviewTime } from '../utils/interviewPrototype'

type AppState = 'upload' | 'interview'
type MessageRole = 'ai' | 'user'

interface Message {
  role: MessageRole
  text: string
}

const initialMessage =
  '你好！我是你的AI面试官。我已经阅读了你的简历，看起来你在前端开发方面有不错的经验。我们先从自我介绍开始吧？'

const appState = ref<AppState>('upload')
const router = useRouter()
const taskStore = useTaskStore()
const resumeFile = ref<File | null>(null)
const codeFile = ref<File | null>(null)
const jobPosition = ref('')
const jdText = ref('')
const isSubmitting = ref(false)
const resumeDrag = ref(false)
const codeDrag = ref(false)
const inputText = ref('')
const interviewTimer = ref(0)
const messages = ref<Message[]>([{ role: 'ai', text: initialMessage }])
const resumeInput = ref<HTMLInputElement>()
const codeInput = ref<HTMLInputElement>()
const messagesEnd = ref<HTMLElement>()

let timerId: number | undefined
let replyId: number | undefined

const formattedTime = computed(() => formatInterviewTime(interviewTimer.value))
const canStart = computed(() => Boolean(resumeFile.value) && !isSubmitting.value)

watch(appState, (state) => {
  window.clearInterval(timerId)
  timerId = undefined

  if (state === 'interview') {
    timerId = window.setInterval(() => {
      interviewTimer.value += 1
    }, 1000)
  }
})

watch(
  messages,
  () => {
    if (appState.value !== 'interview') return
    void nextTick(() => messagesEnd.value?.scrollIntoView({ behavior: 'smooth' }))
  },
  { deep: true },
)

onBeforeUnmount(() => {
  window.clearInterval(timerId)
  window.clearTimeout(replyId)
})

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

async function startAnalysis() {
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

    taskStore.setCurrentTask(task.id)
    await router.push({ name: 'parse-progress', query: { taskId: task.id } })
  } catch (error) {
    ElMessage.error(resolveUploadError(error))
  } finally {
    isSubmitting.value = false
  }
}

function sendMessage(text = inputText.value) {
  const answer = text.trim()
  if (!answer) return

  messages.value.push({ role: 'user', text: answer })
  inputText.value = ''

  window.clearTimeout(replyId)
  replyId = window.setTimeout(() => {
    messages.value.push({
      role: 'ai',
      text: '很不错的背景。我看到你在上一个项目中优化了首屏加载速度，能具体讲讲你是怎么排查性能瓶颈并解决的吗？',
    })
  }, 1500)
}

function handleAnswerKeydown(event: KeyboardEvent) {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    sendMessage()
  }
}

function autoGenerateAnswer() {
  inputText.value =
    '你好，面试官。我叫张三，有三年的前端开发经验。主要使用 Vue、React 和 TypeScript，曾主导过企业级 SaaS 管理平台的重构，期间通过路由拆分、资源懒加载和接口并发优化，将首屏加载速度提升了 40%。'
}

function endInterview() {
  appState.value = 'upload'
  interviewTimer.value = 0
  inputText.value = ''
  messages.value = [{ role: 'ai', text: initialMessage }]
}

function returnToUpload() {
  appState.value = 'upload'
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
  return '材料上传失败，请检查文件类型和后端服务状态'
}
</script>

<template>
  <div class="prototype-shell">
    <header class="prototype-header">
      <RouterLink class="brand-mark" to="/">
        <span class="brand-symbol">
          <el-icon><MagicStick /></el-icon>
        </span>
        <span>AI Interview Pro</span>
      </RouterLink>

      <div class="header-actions">
        <div v-if="appState === 'interview'" class="timer-pill">
          <el-icon><Clock /></el-icon>
          {{ formattedTime }}
        </div>

        <button v-if="appState === 'interview'" class="end-button" type="button" @click="endInterview">
          <el-icon><SwitchButton /></el-icon>
          结束面试
        </button>

        <template v-else>
          <button class="history-button" type="button">
            <el-icon><Tickets /></el-icon>
            历史记录
          </button>
          <div class="avatar-dot" aria-label="用户">
            <el-icon><User /></el-icon>
          </div>
        </template>
      </div>
    </header>

    <main class="prototype-main">
      <Transition name="screen-fade" mode="out-in">
        <section v-if="appState === 'upload'" key="upload" class="upload-screen">
          <div class="hero-copy">
            <h1>准备材料，开启 <span>定制化面试</span></h1>
            <p>提供越丰富的背景信息，AI 模拟面试将越贴近真实场景。</p>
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
                    <input
                      ref="codeInput"
                      class="hidden-input"
                      type="file"
                      accept=".zip"
                      @change="selectFile($event, 'code')"
                    />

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
                      <p>点击或拖拽上传源码 (.zip)</p>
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
                      placeholder="在此粘贴您要投递的岗位描述（要求、职责等）。&#10;AI 将据此为您量身定制更精准的面试题，重点考察岗位所看重的技能..."
                    />
                  </div>
                </div>
              </div>
            </div>

            <div class="action-bar">
              <p :class="{ ready: canStart }">
                <el-icon v-if="canStart"><Check /></el-icon>
                <span>{{ canStart ? '核心资料已就绪' : '请先上传您的个人简历以继续' }}</span>
              </p>
              <button class="primary-action" type="button" :disabled="!canStart" @click="startAnalysis">
                {{ isSubmitting ? '上传中...' : '开始解析' }}
                <el-icon><ArrowRight /></el-icon>
              </button>
            </div>
          </div>

          <div class="feature-row">
            <article>
              <el-icon><Stopwatch /></el-icon>
              <h3>真实场景模拟</h3>
              <p>还原大厂面试流程与压迫感</p>
            </article>
            <article>
              <el-icon><Files /></el-icon>
              <h3>结合源码挖掘</h3>
              <p>基于上传的代码进行深度追问</p>
            </article>
            <article>
              <el-icon><Position /></el-icon>
              <h3>实时评估反馈</h3>
              <p>多维度的表现分析与改进建议</p>
            </article>
          </div>
        </section>

        <section v-else key="interview" class="interview-screen">
          <div class="conversation-header">
            <button class="back-button" type="button" aria-label="返回上传页" @click="returnToUpload">
              <el-icon><ArrowLeft /></el-icon>
            </button>

            <div class="interviewer-profile">
              <span class="interviewer-avatar">
                <el-icon><MagicStick /></el-icon>
                <i aria-hidden="true" />
              </span>
              <span class="interviewer-copy">
                <strong>AI 面试官</strong>
                <small>{{ jobPosition ? `正在面试: ${jobPosition}` : '在线' }}</small>
              </span>
            </div>
          </div>

          <div class="message-list">
            <div
              v-for="(message, index) in messages"
              :key="`${message.role}-${index}`"
              class="message-row"
              :class="{ user: message.role === 'user' }"
            >
              <span class="message-avatar">
                <el-icon>
                  <MagicStick v-if="message.role === 'ai'" />
                  <User v-else />
                </el-icon>
              </span>
              <div class="message-body">
                <small>{{ message.role === 'ai' ? 'AI 面试官' : '你' }}</small>
                <p>{{ message.text }}</p>
              </div>
            </div>
            <span ref="messagesEnd" />
          </div>

          <div class="chat-composer">
            <div class="composer-tools">
              <button type="button" @click="autoGenerateAnswer">
                <el-icon><MagicStick /></el-icon>
                不知道怎么回答？自动生成
              </button>
            </div>

            <div class="composer-box">
              <textarea
                v-model="inputText"
                placeholder="输入你的回答... (按 Enter 发送)"
                @keydown="handleAnswerKeydown"
              />
              <button type="button" :disabled="!inputText.trim()" @click="sendMessage()">
                <el-icon><Position /></el-icon>
              </button>
            </div>
          </div>
        </section>
      </Transition>
    </main>
  </div>
</template>

<style scoped>
.prototype-shell {
  min-height: 100vh;
  color: var(--figma-foreground);
  background: var(--figma-background);
}

.prototype-header {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  height: 64px;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid rgba(0, 0, 0, 0.08);
  background: rgba(255, 255, 255, 0.86);
  padding: 0 24px;
  backdrop-filter: blur(16px);
}

.brand-mark,
.header-actions,
.history-button,
.timer-pill,
.end-button {
  display: flex;
  align-items: center;
}

.brand-mark {
  gap: 8px;
  color: var(--figma-primary);
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0;
}

.brand-symbol {
  display: inline-flex;
  font-size: 21px;
}

.header-actions {
  gap: 16px;
}

.history-button,
.end-button {
  border: 0;
  background: transparent;
  cursor: pointer;
  gap: 6px;
  color: var(--figma-muted-foreground);
  font-size: 14px;
  font-weight: 600;
  transition: color 0.2s ease, background 0.2s ease;
}

.history-button:hover {
  color: var(--figma-foreground);
}

.timer-pill,
.end-button {
  border-radius: 999px;
  padding: 6px 12px;
}

.timer-pill {
  gap: 7px;
  background: rgba(236, 236, 240, 0.66);
  color: var(--figma-muted-foreground);
  font-size: 14px;
  font-weight: 700;
}

.end-button {
  color: var(--figma-destructive);
}

.end-button:hover {
  background: rgba(212, 24, 61, 0.08);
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

.prototype-main {
  min-height: calc(100vh - 64px);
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
.icon-button,
.message-avatar {
  display: grid;
  place-items: center;
}

.upload-orb {
  width: 40px;
  height: 40px;
  border-radius: 999px;
  font-size: 20px;
  transition: color 0.2s ease, background 0.2s ease;
}

.upload-orb.primary {
  background: rgba(3, 2, 19, 0.08);
  color: var(--figma-primary);
}

.upload-orb.neutral {
  background: var(--figma-muted);
  color: var(--figma-muted-foreground);
}

.drop-zone:hover .upload-orb.neutral {
  color: var(--figma-primary);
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
  transition: color 0.2s ease, background 0.2s ease;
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

.text-input-wrap input:hover,
.textarea-wrap textarea:hover {
  background: rgba(233, 235, 239, 0.28);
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
  min-width: 154px;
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
  transition: background 0.2s ease, transform 0.2s ease;
}

.primary-action:hover {
  background: rgba(3, 2, 19, 0.9);
}

.primary-action:active {
  transform: scale(0.98);
}

.primary-action:disabled {
  background: var(--figma-muted);
  color: var(--figma-muted-foreground);
  cursor: not-allowed;
  transform: none;
}

.feature-row {
  display: grid;
  width: min(100%, 1024px);
  margin: 24px auto 0;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.feature-row article {
  border: 1px solid rgba(0, 0, 0, 0.08);
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.62);
  padding: 18px;
}

.feature-row .el-icon {
  color: var(--figma-primary);
  font-size: 22px;
}

.feature-row h3 {
  margin: 9px 0 4px;
  font-size: 16px;
  font-weight: 800;
}

.feature-row p {
  margin: 0;
  color: var(--figma-muted-foreground);
  font-size: 13px;
  line-height: 1.55;
}

.interview-screen {
  position: relative;
  display: flex;
  width: min(100%, 1152px);
  min-height: calc(100vh - 64px);
  margin: 0 auto;
  flex-direction: column;
  border-right: 1px solid rgba(0, 0, 0, 0.08);
  border-left: 1px solid rgba(0, 0, 0, 0.08);
  background: var(--figma-card);
  box-shadow: 0 1px 2px rgba(3, 2, 19, 0.08);
}

.conversation-header {
  position: sticky;
  top: 0;
  z-index: 12;
  display: flex;
  min-height: 65px;
  align-items: center;
  border-bottom: 1px solid rgba(0, 0, 0, 0.08);
  background: rgba(255, 255, 255, 0.76);
  padding: 12px 16px;
  backdrop-filter: blur(24px);
}

.back-button {
  display: grid;
  width: 32px;
  height: 32px;
  place-items: center;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--figma-primary);
  cursor: pointer;
  font-size: 24px;
  margin-left: -4px;
  transition: background 0.2s ease;
}

.back-button:hover {
  background: rgba(3, 2, 19, 0.08);
}

.interviewer-profile {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-left: 12px;
}

.interviewer-avatar {
  position: relative;
  display: grid;
  width: 40px;
  height: 40px;
  place-items: center;
  border-radius: 999px;
  background: linear-gradient(135deg, var(--figma-primary), #3b82f6);
  color: #ffffff;
  font-size: 20px;
  box-shadow: 0 1px 3px rgba(3, 2, 19, 0.12);
}

.interviewer-avatar i {
  position: absolute;
  right: 0;
  bottom: 0;
  width: 10px;
  height: 10px;
  border: 2px solid var(--figma-card);
  border-radius: 999px;
  background: #22c55e;
}

.interviewer-copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
  justify-content: center;
  gap: 2px;
}

.interviewer-copy strong {
  color: var(--figma-foreground);
  font-size: 16px;
  font-weight: 700;
  line-height: 1.15;
}

.interviewer-copy small {
  max-width: min(42vw, 400px);
  overflow: hidden;
  color: var(--figma-muted-foreground);
  font-size: 12px;
  font-weight: 700;
  line-height: 1.15;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.message-list {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 24px;
  overflow-y: auto;
  padding: 24px 24px 184px;
}

.message-row {
  display: flex;
  gap: 16px;
  width: 100%;
  animation: message-rise 0.25s ease both;
}

.message-row.user {
  flex-direction: row-reverse;
}

.message-avatar {
  width: 40px;
  height: 40px;
  flex: 0 0 auto;
  border: 1px solid rgba(0, 0, 0, 0.08);
  border-radius: 999px;
  background: rgba(3, 2, 19, 0.08);
  color: var(--figma-primary);
  box-shadow: 0 1px 2px rgba(3, 2, 19, 0.08);
}

.message-row.user .message-avatar {
  border: 0;
  background: linear-gradient(135deg, #030213, #60a5fa);
  color: #ffffff;
}

.message-body {
  display: flex;
  max-width: min(80%, 720px);
  flex-direction: column;
  gap: 4px;
}

.message-body small {
  margin: 0 4px;
  color: rgba(113, 113, 130, 0.88);
  font-size: 12px;
  font-weight: 700;
}

.message-row.user .message-body small {
  text-align: right;
}

.message-body p {
  margin: 0;
  border: 1px solid var(--figma-border);
  border-radius: 18px 18px 18px 4px;
  background: rgba(236, 236, 240, 0.48);
  color: var(--figma-foreground);
  font-size: 15px;
  line-height: 1.65;
  padding: 14px 20px;
}

.message-row.user .message-body p {
  border-color: transparent;
  border-radius: 18px 18px 4px 18px;
  background: var(--figma-primary);
  color: var(--figma-primary-foreground);
  box-shadow: 0 10px 24px rgba(3, 2, 19, 0.16);
}

.chat-composer {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  padding: 48px 24px 24px;
  background: linear-gradient(to top, var(--figma-card) 72%, rgba(255, 255, 255, 0));
}

.composer-tools {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 12px;
}

.composer-tools button {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  border: 1px solid var(--figma-border);
  border-radius: 999px;
  background: #ffffff;
  color: var(--figma-foreground);
  cursor: pointer;
  font-size: 14px;
  font-weight: 700;
  padding: 8px 16px;
  box-shadow: 0 1px 2px rgba(3, 2, 19, 0.08);
  transition: background 0.2s ease, transform 0.2s ease;
}

.composer-tools button:hover {
  background: var(--figma-accent);
}

.composer-tools .el-icon {
  color: #f59e0b;
}

.composer-box {
  display: flex;
  align-items: flex-end;
  gap: 12px;
  border: 1px solid var(--figma-border);
  border-radius: 24px;
  background: #ffffff;
  padding: 8px;
  box-shadow: 0 1px 2px rgba(3, 2, 19, 0.08);
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.composer-box:focus-within {
  border-color: var(--figma-primary);
  box-shadow: 0 0 0 4px rgba(3, 2, 19, 0.08);
}

.composer-box textarea {
  min-height: 44px;
  max-height: 128px;
  flex: 1;
  resize: none;
  border: 0;
  background: transparent;
  color: var(--figma-foreground);
  font: inherit;
  font-size: 15px;
  line-height: 1.5;
  outline: none;
  padding: 12px 16px;
}

.composer-box textarea::placeholder {
  color: rgba(113, 113, 130, 0.66);
}

.composer-box button {
  display: grid;
  width: 44px;
  height: 44px;
  flex: 0 0 auto;
  place-items: center;
  border: 0;
  border-radius: 999px;
  background: var(--figma-primary);
  color: var(--figma-primary-foreground);
  cursor: pointer;
  font-size: 20px;
  transition: background 0.2s ease, transform 0.2s ease;
}

.composer-box button:active {
  transform: scale(0.96);
}

.composer-box button:disabled {
  background: var(--figma-muted);
  color: var(--figma-muted-foreground);
  cursor: not-allowed;
  transform: none;
}

.screen-fade-enter-active,
.screen-fade-leave-active {
  transition: opacity 0.28s ease, transform 0.28s ease;
}

.screen-fade-enter-from {
  opacity: 0;
  transform: translateY(18px);
}

.screen-fade-leave-to {
  opacity: 0;
  transform: scale(0.98);
}

@keyframes message-rise {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (max-width: 900px) {
  .form-grid,
  .feature-row {
    grid-template-columns: 1fr;
  }

  .hero-copy h1 {
    font-size: 38px;
  }

  .grow-field {
    min-height: 240px;
  }
}

@media (max-width: 640px) {
  .prototype-header {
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

  .prototype-main {
    min-height: calc(100vh - 96px);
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

  .message-list {
    padding: 20px 16px 184px;
  }

  .conversation-header {
    min-height: 64px;
    padding: 12px 14px;
  }

  .interviewer-profile {
    margin-left: 8px;
  }

  .interviewer-copy small {
    max-width: 210px;
  }

  .message-body {
    max-width: 85%;
  }

  .chat-composer {
    padding: 48px 16px 18px;
  }
}
</style>
