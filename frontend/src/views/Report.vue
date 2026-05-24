<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, DocumentChecked, WarningFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import MarkdownIt from 'markdown-it'
import { getMockSessionReport } from '../api/report'
import type { InterviewReport, ScoreDimension } from '../types/report'

const route = useRoute()
const router = useRouter()
const sessionId = computed(() => String(route.query.sessionId ?? ''))
const taskId = computed(() => String(route.query.taskId ?? report.value?.taskId ?? ''))
const report = ref<InterviewReport | null>(null)
const isLoading = ref(false)
const markdown = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
})

const answeredRecords = computed(() => report.value?.records.filter((record) => record.userAnswer) ?? [])
const lowestScoreRecords = computed(() =>
  [...answeredRecords.value]
    .filter((record) => typeof record.scoreTotal === 'number')
    .sort((a, b) => Number(a.scoreTotal ?? 0) - Number(b.scoreTotal ?? 0))
    .slice(0, 3),
)

onMounted(async () => {
  if (!sessionId.value) {
    ElMessage.error('缺少会话 ID')
    await router.replace({ name: 'upload' })
    return
  }
  await loadReport()
})

async function loadReport() {
  isLoading.value = true
  try {
    report.value = await getMockSessionReport(sessionId.value)
  } catch (error) {
    ElMessage.error(resolveError(error, '报告读取失败'))
  } finally {
    isLoading.value = false
  }
}

function dimensionLevel(dimension: ScoreDimension) {
  if (dimension.score >= 85) return 'strong'
  if (dimension.score >= 70) return 'steady'
  return 'risk'
}

function renderMarkdown(value: string) {
  return markdown.render(value)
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
  <div class="report-shell">
    <header class="report-header">
      <RouterLink class="brand-mark" to="/">
        <span class="brand-symbol"><el-icon><DocumentChecked /></el-icon></span>
        <span>InterviewLens</span>
      </RouterLink>
      <div class="header-actions">
        <button class="ghost-action" type="button" @click="router.push({ name: 'mock-interview', query: { taskId, sessionId } })">
          <el-icon><ArrowLeft /></el-icon>
          返回面试
        </button>
      </div>
    </header>

    <main class="report-main">
      <section class="report-hero">
        <div>
          <p class="eyebrow">面试复盘报告</p>
          <h1>结束后的统一评分</h1>
          <p>报告基于本次模拟面试的完整作答记录生成，AI 生成内容仅供复盘参考。</p>
        </div>
        <div v-if="report" class="score-gauge">
          <span>{{ report.overallScore }}</span>
          <small>总体评分</small>
        </div>
      </section>

      <section v-if="isLoading" class="empty-state">正在读取报告...</section>
      <section v-else-if="!report" class="empty-state">
        <strong>暂未生成报告</strong>
        <span>请先在模拟面试中点击“结束面试”。</span>
      </section>

      <template v-else>
        <section class="summary-band">
          <div>
            <strong>关键短板</strong>
            <p>{{ report.weaknessSummary }}</p>
          </div>
          <div>
            <strong>复习计划</strong>
            <p>{{ report.reviewPlan }}</p>
          </div>
        </section>

        <section class="dimension-section">
          <div class="section-heading">
            <h2>能力维度</h2>
            <span>{{ report.dimensionScores.length }} 个固定评分维度</span>
          </div>
          <div class="dimension-grid">
            <article
              v-for="dimension in report.dimensionScores"
              :key="dimension.key"
              class="dimension-item"
              :class="dimensionLevel(dimension)"
            >
              <div class="dimension-topline">
                <strong>{{ dimension.name }}</strong>
                <span>{{ dimension.score }}</span>
              </div>
              <div class="dimension-meter" aria-hidden="true">
                <i :style="{ width: `${dimension.score}%` }" />
              </div>
              <p>{{ dimension.reason }}</p>
            </article>
          </div>
        </section>

        <section class="risk-section">
          <div class="section-heading">
            <h2>高风险问题</h2>
            <span>优先复盘低分和证据不足的回答</span>
          </div>
          <div v-if="report.highRiskQuestions.length" class="risk-list">
            <article v-for="risk in report.highRiskQuestions" :key="risk.recordId" class="risk-item">
              <span class="risk-icon"><el-icon><WarningFilled /></el-icon></span>
              <div>
                <strong>{{ risk.question }}</strong>
                <p>{{ risk.risk }}</p>
              </div>
              <span class="risk-score">{{ risk.score }}</span>
            </article>
          </div>
          <p v-else class="muted-line">本次没有明显高风险问题。</p>
        </section>

        <section class="answer-section">
          <div class="section-heading">
            <h2>低分回答复盘</h2>
            <span>展示最多 3 条优先改进项</span>
          </div>
          <article v-for="record in lowestScoreRecords" :key="record.id" class="answer-review">
            <div class="answer-score">{{ record.scoreTotal }}</div>
            <div class="answer-copy">
              <strong>{{ record.questionText }}</strong>
              <p class="original-answer">{{ record.userAnswer }}</p>
              <p v-if="record.improvementAdvice" class="advice">{{ record.improvementAdvice }}</p>
              <div v-if="record.betterAnswer" class="better-answer">
                <span>可复述优化回答</span>
                <p>{{ record.betterAnswer }}</p>
              </div>
            </div>
          </article>
        </section>

        <section class="markdown-section">
          <div class="section-heading">
            <h2>完整报告</h2>
            <span>Markdown 复盘正文</span>
          </div>
          <article class="markdown-body" v-html="renderMarkdown(report.reportMarkdown)" />
        </section>
      </template>
    </main>
  </div>
</template>

<style scoped>
.report-shell {
  min-height: 100vh;
  background: #f6f7f4;
  color: var(--figma-foreground);
}

.report-header,
.brand-mark,
.header-actions,
.ghost-action {
  display: flex;
  align-items: center;
}

.report-header {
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
  color: #2563eb;
  font-size: 22px;
}

button {
  font: inherit;
}

.ghost-action {
  gap: 8px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--figma-muted-foreground);
  cursor: pointer;
  font-weight: 750;
  padding: 9px 12px;
}

.report-main {
  width: min(1120px, 100%);
  margin: 0 auto;
  padding: 28px 24px 64px;
}

.report-hero {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 24px;
  align-items: end;
  border-bottom: 1px solid rgba(0, 0, 0, 0.08);
  padding: 18px 0 28px;
}

.eyebrow {
  margin: 0 0 8px;
  color: #2563eb;
  font-size: 13px;
  font-weight: 850;
}

.report-hero h1 {
  margin: 0;
  font-size: clamp(30px, 4vw, 44px);
  line-height: 1.16;
}

.report-hero p {
  max-width: 720px;
  margin: 10px 0 0;
  color: var(--figma-muted-foreground);
}

.score-gauge {
  display: grid;
  width: 132px;
  height: 132px;
  place-items: center;
  border: 1px solid #bfdbfe;
  border-radius: 8px;
  background: #eff6ff;
  color: #1d4ed8;
}

.score-gauge span {
  display: block;
  font-size: 44px;
  font-weight: 900;
  line-height: 1;
}

.score-gauge small {
  color: #1e40af;
  font-weight: 800;
}

.summary-band,
.dimension-section,
.risk-section,
.answer-section,
.markdown-section,
.empty-state {
  margin-top: 24px;
}

.summary-band {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.summary-band > div,
.dimension-item,
.risk-item,
.answer-review,
.markdown-body,
.empty-state {
  border: 1px solid var(--figma-border);
  border-radius: 8px;
  background: #ffffff;
}

.summary-band > div {
  padding: 18px;
}

.summary-band strong,
.section-heading h2 {
  margin: 0;
}

.summary-band p,
.dimension-item p,
.risk-item p,
.original-answer,
.advice,
.better-answer p,
.muted-line {
  color: #4b5563;
  line-height: 1.7;
}

.section-heading {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.section-heading h2 {
  font-size: 22px;
}

.section-heading span,
.muted-line {
  color: var(--figma-muted-foreground);
  font-size: 14px;
}

.dimension-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.dimension-item {
  padding: 16px;
}

.dimension-topline {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.dimension-topline span {
  color: #111827;
  font-size: 24px;
  font-weight: 900;
}

.dimension-meter {
  height: 8px;
  overflow: hidden;
  border-radius: 999px;
  background: #e5e7eb;
  margin: 12px 0;
}

.dimension-meter i {
  display: block;
  height: 100%;
  border-radius: inherit;
}

.dimension-item.strong .dimension-meter i {
  background: #059669;
}

.dimension-item.steady .dimension-meter i {
  background: #2563eb;
}

.dimension-item.risk .dimension-meter i {
  background: #dc2626;
}

.risk-list {
  display: grid;
  gap: 12px;
}

.risk-item {
  display: grid;
  grid-template-columns: 42px minmax(0, 1fr) auto;
  gap: 12px;
  align-items: center;
  padding: 14px;
}

.risk-icon {
  display: grid;
  width: 42px;
  height: 42px;
  place-items: center;
  border-radius: 8px;
  background: #fef2f2;
  color: #dc2626;
  font-size: 22px;
}

.risk-score,
.answer-score {
  color: #991b1b;
  font-size: 24px;
  font-weight: 900;
}

.answer-review {
  display: grid;
  grid-template-columns: 72px minmax(0, 1fr);
  gap: 16px;
  padding: 16px;
}

.answer-review + .answer-review {
  margin-top: 12px;
}

.answer-score {
  display: grid;
  width: 72px;
  height: 72px;
  place-items: center;
  border-radius: 8px;
  background: #fef2f2;
}

.original-answer {
  padding-left: 12px;
  border-left: 3px solid #d1d5db;
}

.advice {
  font-weight: 750;
}

.better-answer {
  border-radius: 8px;
  background: #f8fafc;
  padding: 12px 14px;
}

.better-answer span {
  display: block;
  color: #2563eb;
  font-size: 13px;
  font-weight: 850;
  margin-bottom: 6px;
}

.markdown-body {
  padding: 22px;
}

.markdown-body :deep(h1),
.markdown-body :deep(h2),
.markdown-body :deep(h3) {
  margin: 18px 0 10px;
}

.markdown-body :deep(h1:first-child),
.markdown-body :deep(h2:first-child) {
  margin-top: 0;
}

.markdown-body :deep(p),
.markdown-body :deep(li) {
  color: #374151;
  line-height: 1.75;
}

.empty-state {
  display: flex;
  min-height: 300px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 8px;
  color: var(--figma-muted-foreground);
  padding: 32px;
  text-align: center;
}

.empty-state strong {
  color: var(--figma-foreground);
  font-size: 18px;
}

@media (max-width: 820px) {
  .report-hero,
  .summary-band,
  .dimension-grid {
    grid-template-columns: 1fr;
  }

  .score-gauge {
    width: 100%;
    height: auto;
    padding: 20px;
  }

  .report-header {
    height: auto;
    align-items: stretch;
    flex-direction: column;
    gap: 10px;
    padding: 12px 18px;
  }
}
</style>
