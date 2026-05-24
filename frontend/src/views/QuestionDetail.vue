<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  ChatLineRound,
  MagicStick,
  Memo,
  Reading,
  Tickets,
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import MarkdownIt from 'markdown-it'
import { generateAnswer, getQuestion } from '../api/question'
import type { QuestionDetail, ReferenceAnswer } from '../types/question'

const route = useRoute()
const router = useRouter()
const questionId = computed(() => String(route.params.questionId ?? ''))
const taskId = computed(() => String(route.query.taskId ?? ''))

const detail = ref<QuestionDetail | null>(null)
const isLoading = ref(false)
const isGeneratingAnswer = ref(false)
const markdown = new MarkdownIt({ html: false, linkify: true, breaks: true })

onMounted(async () => {
  if (!questionId.value) {
    ElMessage.error('缺少题目 ID')
    await router.replace({ name: 'upload' })
    return
  }
  await loadDetail()
})

async function loadDetail() {
  isLoading.value = true
  try {
    detail.value = await getQuestion(questionId.value)
  } catch (error) {
    ElMessage.error(resolveError(error, '题目详情读取失败'))
  } finally {
    isLoading.value = false
  }
}

async function handleGenerateAnswer() {
  if (!questionId.value || isGeneratingAnswer.value) return
  isGeneratingAnswer.value = true
  try {
    const answer = await generateAnswer(questionId.value)
    if (detail.value) {
      detail.value = { ...detail.value, answer }
    }
    ElMessage.success('参考答案生成完成')
  } catch (error) {
    ElMessage.error(resolveError(error, '参考答案生成失败'))
  } finally {
    isGeneratingAnswer.value = false
  }
}

async function enterMockInterview() {
  await router.push({ name: 'mock-interview', query: { taskId: detail.value?.question.taskId ?? taskId.value } })
}

function renderAnswer(value: string) {
  return markdown.render(value || '')
}

function resolveError(error: unknown, fallback: string) {
  if (typeof error === 'object' && error && 'response' in error) {
    const response = (error as { response?: { data?: { message?: string } } }).response
    if (response?.data?.message) return response.data.message
  }
  return fallback
}

function answerOrNull(answer?: ReferenceAnswer | null) {
  return answer ?? null
}

function label(value: string) {
  const labels: Record<string, string> = {
    RESUME_DEEP_DIVE: '简历深挖',
    PROJECT: '项目经历',
    SOURCE_CODE: '源码实现',
    JAVA_BASIC: 'Java 基础',
    DATABASE: '数据库',
    CACHE: '缓存',
    SYSTEM_DESIGN: '系统设计',
    AI_APP: 'AI 应用',
    AI_AGENT: 'AI Agent',
    BEHAVIOR: '行为面试',
    BASIC: '基础',
    MEDIUM: '中等',
    ADVANCED: '进阶',
    RESUME: '简历',
    JD: 'JD',
    KNOWLEDGE_BASE: '知识库',
  }
  return labels[value] ?? value
}

function sourceLabel(value: string) {
  const labels: Record<string, string> = {
    RESUME: '简历',
    SOURCE_CODE: '源码',
    JD: 'JD',
    KNOWLEDGE_BASE: '知识库',
  }
  return labels[value] ?? value
}
</script>

<template>
  <div class="detail-shell">
    <header class="detail-header">
      <RouterLink class="brand-mark" to="/">
        <span class="brand-symbol"><el-icon><Tickets /></el-icon></span>
        <span>InterviewLens</span>
      </RouterLink>
      <button class="ghost-action" type="button" @click="router.push({ name: 'workspace', query: { taskId } })">
        <el-icon><ArrowLeft /></el-icon>
        返回工作台
      </button>
    </header>

    <main class="detail-main">
      <div v-if="isLoading || !detail" class="loading-state">正在读取题目详情...</div>
      <template v-else>
        <section class="question-panel">
          <p class="eyebrow">题目详情</p>
          <h1>{{ detail.question.title }}</h1>
          <p class="question-text">{{ detail.question.questionText }}</p>
          <div class="meta-line">
            <span>{{ label(detail.question.questionType) }}</span>
            <span>{{ label(detail.question.difficulty) }}</span>
            <span>{{ sourceLabel(detail.question.sourceBasis) }}</span>
            <span>{{ detail.question.priority }}</span>
            <span>顺序 {{ detail.question.sourceOrder ?? '-' }}</span>
          </div>
        </section>

        <section class="detail-grid">
          <aside class="side-panel">
            <article>
              <h2><el-icon><Memo /></el-icon> 考察点</h2>
              <ul>
                <li v-for="point in detail.question.competencyPoints" :key="point">{{ point }}</li>
              </ul>
            </article>
            <article>
              <h2><el-icon><ChatLineRound /></el-icon> 追问方向</h2>
              <ul>
                <li v-for="direction in detail.question.followUpDirections" :key="direction">{{ direction }}</li>
              </ul>
            </article>
            <button class="primary-action wide" type="button" @click="enterMockInterview">
              进入模拟
            </button>
          </aside>

          <section class="answer-panel">
            <div class="answer-toolbar">
              <div>
                <h2><el-icon><Reading /></el-icon> 参考答案</h2>
                <p>AI 生成，仅供参考。练习时应结合自己的真实经历调整表达。</p>
              </div>
              <button class="primary-action" type="button" :disabled="isGeneratingAnswer" @click="handleGenerateAnswer">
                <el-icon><MagicStick /></el-icon>
                {{ isGeneratingAnswer ? '生成中...' : answerOrNull(detail.answer) ? '重新生成答案' : '生成答案' }}
              </button>
            </div>

            <div v-if="!answerOrNull(detail.answer)" class="empty-answer">
              <strong>还没有参考答案</strong>
              <span>点击生成后会写入 reference_answers，并回显在当前页面。</span>
            </div>

            <div v-else class="answer-stack">
              <article>
                <h3>面试口语版</h3>
                <div class="markdown-body" v-html="renderAnswer(detail.answer!.directAnswer)" />
              </article>
              <article>
                <h3>详细理解版</h3>
                <div class="markdown-body" v-html="renderAnswer(detail.answer!.detailAnswer)" />
              </article>
              <article>
                <h3>项目关联</h3>
                <p>{{ detail.answer!.projectRelation }}</p>
              </article>
              <article>
                <h3>常见坑点</h3>
                <p>{{ detail.answer!.caveats }}</p>
              </article>
            </div>
          </section>
        </section>
      </template>
    </main>
  </div>
</template>

<style scoped>
.detail-shell {
  min-height: 100vh;
  background: #f7f8fa;
  color: var(--figma-foreground);
}

.detail-header,
.brand-mark,
.ghost-action,
.primary-action,
.meta-line,
.answer-toolbar,
.side-panel h2,
.answer-toolbar h2 {
  display: flex;
  align-items: center;
}

.detail-header {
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

.ghost-action,
.primary-action {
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

.primary-action {
  justify-content: center;
  background: var(--figma-primary);
  color: var(--figma-primary-foreground);
  padding: 10px 16px;
}

.primary-action:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

.primary-action.wide {
  width: 100%;
}

.detail-main {
  width: min(1180px, 100%);
  margin: 0 auto;
  padding: 28px 24px 56px;
}

.question-panel {
  border-bottom: 1px solid rgba(0, 0, 0, 0.08);
  padding: 18px 0 26px;
}

.eyebrow {
  margin: 0 0 8px;
  color: #0f766e;
  font-size: 13px;
  font-weight: 850;
}

.question-panel h1 {
  max-width: 900px;
  margin: 0;
  font-size: clamp(28px, 3.4vw, 40px);
  line-height: 1.18;
}

.question-text {
  max-width: 900px;
  margin: 14px 0 0;
  color: #334155;
  font-size: 18px;
  line-height: 1.65;
}

.meta-line {
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 16px;
}

.meta-line span {
  border-radius: 999px;
  background: #ecfdf5;
  color: #047857;
  font-size: 12px;
  font-weight: 850;
  padding: 5px 10px;
}

.detail-grid {
  display: grid;
  grid-template-columns: 320px minmax(0, 1fr);
  gap: 22px;
  margin-top: 22px;
}

.side-panel,
.answer-panel {
  border: 1px solid var(--figma-border);
  border-radius: 8px;
  background: #ffffff;
}

.side-panel {
  display: flex;
  align-self: start;
  flex-direction: column;
  gap: 18px;
  padding: 18px;
}

.side-panel article {
  border-bottom: 1px solid rgba(0, 0, 0, 0.08);
  padding-bottom: 14px;
}

.side-panel h2,
.answer-toolbar h2 {
  gap: 8px;
  margin: 0;
  font-size: 17px;
}

.side-panel ul {
  margin: 10px 0 0;
  padding-left: 20px;
  color: #334155;
  line-height: 1.6;
}

.answer-panel {
  overflow: hidden;
}

.answer-toolbar {
  justify-content: space-between;
  gap: 18px;
  border-bottom: 1px solid rgba(0, 0, 0, 0.08);
  padding: 18px;
}

.answer-toolbar p {
  margin: 6px 0 0;
  color: var(--figma-muted-foreground);
}

.empty-answer,
.loading-state {
  display: flex;
  min-height: 280px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 8px;
  color: var(--figma-muted-foreground);
  padding: 32px;
  text-align: center;
}

.empty-answer strong {
  color: var(--figma-foreground);
  font-size: 18px;
}

.answer-stack {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 18px;
}

.answer-stack article {
  border: 1px solid rgba(0, 0, 0, 0.08);
  border-radius: 8px;
  background: #fafafa;
  padding: 16px;
}

.answer-stack h3 {
  margin: 0 0 10px;
  font-size: 15px;
}

.answer-stack p,
.markdown-body {
  margin: 0;
  color: #334155;
  line-height: 1.75;
}

.markdown-body :deep(p) {
  margin: 0 0 12px;
}

.markdown-body :deep(p:last-child) {
  margin-bottom: 0;
}

@media (max-width: 900px) {
  .detail-grid {
    grid-template-columns: 1fr;
  }

  .answer-toolbar {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>
