export type QuestionType =
  | 'RESUME_DEEP_DIVE'
  | 'PROJECT'
  | 'SOURCE_CODE'
  | 'JAVA_BASIC'
  | 'DATABASE'
  | 'CACHE'
  | 'SYSTEM_DESIGN'
  | 'AI_APP'
  | 'AI_AGENT'
  | 'BEHAVIOR'

export type Difficulty = 'BASIC' | 'MEDIUM' | 'ADVANCED'
export type SourceBasis = 'RESUME' | 'SOURCE_CODE' | 'JD' | 'KNOWLEDGE_BASE'
export type Priority = 'P0' | 'P1' | 'P2'

export interface QuestionSummary {
  id: string
  taskId: string
  title: string
  questionText: string
  questionType: QuestionType
  difficulty: Difficulty
  sourceBasis: SourceBasis
  competencyPoints: string[]
  followUpDirections: string[]
  priority: Priority
  status: string
  sourceOrder?: number | null
  createdAt: string
}

export interface ReferenceAnswer {
  id: string
  questionId: string
  answerType: 'STAR' | 'TECHNICAL' | 'MIXED'
  directAnswer: string
  detailAnswer: string
  projectRelation: string
  caveats: string
  createdAt: string
  updatedAt: string
}

export interface QuestionDetail {
  question: QuestionSummary
  answer?: ReferenceAnswer | null
}

export interface QuestionBankItem {
  question: QuestionSummary
  answer?: ReferenceAnswer | null
}

export interface QuestionBankGroup {
  groupKey: string
  title: string
  items: QuestionBankItem[]
}

export interface QuestionGenerateOptions {
  count?: number
}

export interface QuestionBankGenerationJob {
  jobId: string
}

export interface QuestionBankGenerationEvent {
  jobId: string
  taskId: string
  status: 'RUNNING' | 'COMPLETED' | 'PARTIAL_COMPLETED' | 'FAILED'
  progress: number
  stage: string
  message: string
  questionBank: QuestionBankGroup[]
  downloadUrl?: string | null
  fileName?: string | null
  updatedAt: string
}
