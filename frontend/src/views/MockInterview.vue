<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, Clock, MagicStick, Position, SwitchButton, User } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import MarkdownIt from 'markdown-it'
import {
  createMockSession,
  endMockSession,
  generateAnswerDraft,
  generateNextQuestion,
  getMockSession,
  submitMockAnswer,
} from '../api/mockInterview'
import { generateMockSessionReport } from '../api/report'
import type { ConversationMessage, MockSessionResponse } from '../types/mockInterview'
import { formatInterviewTime } from '../utils/interviewPrototype'

type MessageRole = 'ai' | 'user'

interface Message {
  role: MessageRole
  text: string
}

const route = useRoute()
const router = useRouter()
const inputText = ref('')
const interviewTimer = ref(0)
const messagesEnd = ref<HTMLElement>()
const messages = ref<Message[]>([])
const generatingQuestion = ref(false)
const generatingAnswer = ref(false)
const finalizingReport = ref(false)
const activeTaskId = ref('')
const activeSessionId = ref('')
const markdown = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
})

let timerId: number | undefined

const formattedTime = computed(() => formatInterviewTime(interviewTimer.value))
const position = computed(() => String(route.query.position ?? ''))
const taskId = computed(() => activeTaskId.value || String(route.query.taskId ?? ''))
const routeSessionId = computed(() => String(route.query.sessionId ?? ''))

watch(
  messages,
  () => {
    void nextTick(() => messagesEnd.value?.scrollIntoView({ behavior: 'smooth' }))
  },
  { deep: true },
)

onMounted(() => {
  timerId = window.setInterval(() => {
    interviewTimer.value += 1
  }, 1000)
  void initializeSession()
})

onBeforeUnmount(() => {
  window.clearInterval(timerId)
})

async function initializeSession() {
  activeTaskId.value = String(route.query.taskId ?? '')
  activeSessionId.value = routeSessionId.value

  if (activeSessionId.value) {
    await restoreSession(activeSessionId.value)
    return
  }

  if (!taskId.value) {
    messages.value.push({
      role: 'ai',
      text: '你好！我是你的AI面试官。我已经阅读了你的简历，看起来你在前端开发方面有不错的经验。我们先从自我介绍开始吧？',
    })
    return
  }

  try {
    generatingQuestion.value = true
    const session = await createMockSession(taskId.value)
    applySession(session)
    await router.replace({
      name: 'mock-interview',
      query: {
        ...route.query,
        taskId: session.taskId,
        sessionId: session.id,
      },
    })
  } catch (error) {
    ElMessage.error(resolveRequestError(error, '模拟面试会话创建失败'))
  } finally {
    generatingQuestion.value = false
  }
}

async function restoreSession(sessionId: string) {
  try {
    generatingQuestion.value = true
    const session = await getMockSession(sessionId)
    applySession(session)
    if (String(route.query.taskId ?? '') !== session.taskId) {
      await router.replace({
        name: 'mock-interview',
        query: {
          ...route.query,
          taskId: session.taskId,
          sessionId: session.id,
        },
      })
    }
  } catch (error) {
    ElMessage.error(resolveRequestError(error, '模拟面试会话恢复失败'))
  } finally {
    generatingQuestion.value = false
  }
}

async function sendMessage(text = inputText.value) {
  const answer = text.trim()
  if (!answer || generatingQuestion.value || finalizingReport.value) return

  messages.value.push({ role: 'user', text: answer })
  inputText.value = ''
  if (activeSessionId.value) {
    await submitAnswer(answer)
    return
  }
  await requestNextQuestion()
}

async function submitAnswer(answer: string) {
  try {
    generatingQuestion.value = true
    const session = await submitMockAnswer(activeSessionId.value, answer)
    applySession(session)
  } catch (error) {
    ElMessage.error(resolveRequestError(error, '面试官追问生成失败'))
  } finally {
    generatingQuestion.value = false
  }
}

async function requestNextQuestion() {
  if (!taskId.value || generatingQuestion.value) return

  try {
    generatingQuestion.value = true
    const response = await generateNextQuestion(taskId.value, toApiMessages())
    messages.value.push({ role: 'ai', text: response.content })
  } catch (error) {
    ElMessage.error(resolveRequestError(error, '面试官提问生成失败'))
  } finally {
    generatingQuestion.value = false
  }
}

function handleAnswerKeydown(event: KeyboardEvent) {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    void sendMessage()
  }
}

async function autoGenerateAnswer() {
  const question = [...messages.value].reverse().find((message) => message.role === 'ai')?.text
  if (!taskId.value || !question || generatingAnswer.value) return

  try {
    generatingAnswer.value = true
    const response = await generateAnswerDraft(taskId.value, question, toApiMessages())
    inputText.value = response.content
  } catch (error) {
    ElMessage.error(resolveRequestError(error, '参考回答生成失败'))
  } finally {
    generatingAnswer.value = false
  }
}

async function goHome() {
  await router.push({ name: 'upload' })
}

async function finishInterview() {
  if (activeSessionId.value) {
    try {
      finalizingReport.value = true
      const session = await endMockSession(activeSessionId.value)
      await generateMockSessionReport(activeSessionId.value)
      await router.push({
        name: 'report',
        query: {
          taskId: session.taskId,
          sessionId: activeSessionId.value,
        },
      })
      return
    } catch (error) {
      ElMessage.error(resolveRequestError(error, '面试报告生成失败'))
    } finally {
      finalizingReport.value = false
    }
  }
  await goHome()
}

function toApiMessages(): ConversationMessage[] {
  return messages.value.map((message) => ({
    role: message.role === 'ai' ? 'AI' : 'USER',
    content: message.text,
  }))
}

function applySession(session: MockSessionResponse) {
  activeTaskId.value = session.taskId
  activeSessionId.value = session.id
  messages.value = session.messages.map((message) => ({
    role: message.role === 'AI' ? 'ai' : 'user',
    text: message.content,
  }))
}

function resolveRequestError(error: unknown, fallback: string) {
  if (typeof error === 'object' && error && 'response' in error) {
    const response = (error as { response?: { data?: { message?: string } } }).response
    if (response?.data?.message) {
      return response.data.message
    }
  }
  return fallback
}

function renderAiMessage(text: string) {
  return markdown.render(text)
}
</script>

<template>
  <div class="interview-shell">
    <header class="app-header">
      <RouterLink class="brand-mark" to="/">
        <span class="brand-symbol">
          <el-icon><MagicStick /></el-icon>
        </span>
        <span>AI Interview Pro</span>
      </RouterLink>

      <div class="header-actions">
        <div class="timer-pill">
          <el-icon><Clock /></el-icon>
          {{ formattedTime }}
        </div>
        <button class="end-button" type="button" :disabled="finalizingReport" @click="finishInterview">
          <el-icon><SwitchButton /></el-icon>
          {{ finalizingReport ? '生成报告中...' : '结束面试' }}
        </button>
      </div>
    </header>

    <main class="interview-main">
      <section class="conversation-panel">
        <div class="conversation-header">
          <button class="back-button" type="button" aria-label="返回首页" @click="goHome">
            <el-icon><ArrowLeft /></el-icon>
          </button>

          <div class="interviewer-profile">
            <span class="interviewer-avatar">
              <el-icon><MagicStick /></el-icon>
              <i aria-hidden="true" />
            </span>
            <span class="interviewer-copy">
              <strong>AI 面试官</strong>
              <small>{{ position ? `正在面试: ${position}` : '在线' }}</small>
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
              <div v-if="message.role === 'ai'" class="message-bubble ai-bubble">
                <div class="message-markdown" v-html="renderAiMessage(message.text)" />
              </div>
              <p v-else class="message-bubble">{{ message.text }}</p>
            </div>
          </div>

          <div v-if="generatingQuestion" class="message-row">
            <span class="message-avatar">
              <el-icon><MagicStick /></el-icon>
            </span>
            <div class="message-body">
              <small>AI 面试官</small>
              <div class="message-bubble ai-bubble">
                <div class="message-markdown">
                  <p>正在结合你的材料生成下一问...</p>
                </div>
              </div>
            </div>
          </div>

          <div v-if="finalizingReport" class="message-row">
            <span class="message-avatar">
              <el-icon><MagicStick /></el-icon>
            </span>
            <div class="message-body">
              <small>AI 面试官</small>
              <div class="message-bubble ai-bubble">
                <div class="message-markdown">
                  <p>正在统一评分并生成面试复盘报告...</p>
                </div>
              </div>
            </div>
          </div>

          <span ref="messagesEnd" />
        </div>

        <div class="chat-composer">
          <div class="composer-tools">
            <button type="button" :disabled="generatingAnswer || generatingQuestion || finalizingReport" @click="autoGenerateAnswer">
              <el-icon><MagicStick /></el-icon>
              {{ generatingAnswer ? '正在生成...' : '不知道怎么回答？自动生成' }}
            </button>
          </div>

          <div class="composer-box">
            <textarea
              v-model="inputText"
              placeholder="输入你的回答... (按 Enter 发送)"
              @keydown="handleAnswerKeydown"
            />
            <button type="button" :disabled="!inputText.trim() || generatingQuestion || finalizingReport" @click="sendMessage()">
              <el-icon><Position /></el-icon>
            </button>
          </div>
        </div>
      </section>
    </main>
  </div>
</template>

<style scoped>
.interview-shell {
  display: flex;
  flex-direction: column;
  width: 100%;
  height: 100vh;
  overflow: hidden;
  color: var(--figma-foreground);
  background: #ffffff;
}

.app-header {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  height: 64px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid rgba(0, 0, 0, 0.05);
  background: rgba(255, 255, 255, 0.8);
  padding: 0 24px;
  backdrop-filter: blur(16px);
}

.brand-mark,
.header-actions,
.timer-pill,
.end-button {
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
  gap: 20px;
}

.timer-pill {
  gap: 7px;
  border-radius: 999px;
  background: rgba(236, 236, 240, 0.72);
  color: var(--figma-muted-foreground);
  font-size: 14px;
  font-weight: 700;
  padding: 6px 12px;
}

.end-button {
  gap: 6px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--figma-destructive);
  cursor: pointer;
  font-size: 14px;
  font-weight: 700;
  padding: 6px 10px;
}

.end-button:hover {
  background: rgba(212, 24, 61, 0.08);
}

.end-button:disabled {
  cursor: not-allowed;
  opacity: 0.58;
}

.interview-main {
  display: flex;
  flex: 1;
  min-height: 0;
  overflow: hidden;
  background: rgba(236, 236, 240, 0.1);
}

.conversation-panel {
  position: relative;
  display: flex;
  width: min(100%, 1400px);
  height: 100%;
  min-height: 0;
  margin: 0 auto;
  flex-direction: column;
  border-right: 1px solid rgba(0, 0, 0, 0.05);
  border-left: 1px solid rgba(0, 0, 0, 0.05);
  background: #ffffff;
  box-shadow: 0 1px 2px rgba(3, 2, 19, 0.05);
}

.conversation-header {
  position: sticky;
  top: 0;
  z-index: 12;
  display: flex;
  min-height: 65px;
  flex: 0 0 auto;
  align-items: center;
  border-bottom: 1px solid rgba(0, 0, 0, 0.05);
  background: rgba(255, 255, 255, 0.75);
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
  border: 2px solid #ffffff;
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
  min-height: 0;
  flex-direction: column;
  gap: 24px;
  overflow-y: auto;
  padding: 24px 24px 160px;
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
  display: grid;
  width: 40px;
  height: 40px;
  flex: 0 0 auto;
  place-items: center;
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
  max-width: min(90%, 1190px);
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

.message-bubble {
  margin: 0;
  border: 1px solid var(--figma-border);
  border-radius: 16px 16px 16px 4px;
  background: rgba(236, 236, 240, 0.3);
  color: var(--figma-foreground);
  font-size: 15px;
  line-height: 1.65;
  padding: 16px 20px;
}

.message-row.user .message-bubble {
  border-color: transparent;
  border-radius: 16px 16px 4px 16px;
  background: var(--figma-primary);
  color: var(--figma-primary-foreground);
  box-shadow: 0 10px 24px rgba(3, 2, 19, 0.16);
}

.message-markdown {
  color: rgba(3, 2, 19, 0.9);
}

.message-markdown :deep(p) {
  margin: 0 0 12px;
}

.message-markdown :deep(p:last-child),
.message-markdown :deep(ul:last-child),
.message-markdown :deep(ol:last-child) {
  margin-bottom: 0;
}

.message-markdown :deep(h3) {
  margin: 16px 0 8px;
  color: var(--figma-foreground);
  font-size: 18px;
  font-weight: 800;
  line-height: 1.4;
}

.message-markdown :deep(h3:first-child) {
  margin-top: 0;
}

.message-markdown :deep(ul),
.message-markdown :deep(ol) {
  margin: 0 0 12px;
  padding-left: 20px;
}

.message-markdown :deep(li) {
  margin-bottom: 4px;
}

.message-markdown :deep(strong) {
  font-weight: 800;
}

.message-markdown :deep(em) {
  font-style: italic;
}

.chat-composer {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  padding: 48px 24px 24px;
  background: linear-gradient(to top, #ffffff 72%, rgba(255, 255, 255, 0));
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
}

.composer-tools button:hover {
  background: var(--figma-accent);
}

.composer-tools button:disabled {
  color: var(--figma-muted-foreground);
  cursor: not-allowed;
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
}

.composer-box button:disabled {
  background: var(--figma-muted);
  color: var(--figma-muted-foreground);
  cursor: not-allowed;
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

@media (max-width: 640px) {
  .app-header {
    height: auto;
    min-height: 64px;
    align-items: flex-start;
    flex-direction: column;
    gap: 10px;
    padding: 12px 16px;
  }

  .header-actions {
    width: 100%;
    justify-content: space-between;
  }

  .conversation-header {
    top: 0;
  }

  .message-list {
    padding: 20px 16px 184px;
  }

  .message-body {
    max-width: 90%;
  }

  .chat-composer {
    padding: 48px 16px 18px;
  }
}
</style>

