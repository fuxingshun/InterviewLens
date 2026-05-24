import type { AnswerRecordResponse } from './mockInterview'

export interface ScoreDimension {
  key: string
  name: string
  score: number
  reason: string
}

export interface HighRiskQuestion {
  recordId: string
  question: string
  score: number
  risk: string
}

export interface InterviewReport {
  id: string
  taskId: string
  sessionId: string
  overallScore: number
  dimensionScores: ScoreDimension[]
  highRiskQuestions: HighRiskQuestion[]
  weaknessSummary: string
  reviewPlan: string
  reportMarkdown: string
  createdAt: string
  records: AnswerRecordResponse[]
}
