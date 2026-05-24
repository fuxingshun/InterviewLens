export type ConversationRole = 'AI' | 'USER'

export interface ConversationMessage {
  role: ConversationRole
  content: string
}

export interface ConversationMessageResponse {
  role: ConversationRole
  content: string
}

export interface GenerateMockQuestionRequest {
  messages: ConversationMessage[]
}

export interface GenerateAnswerDraftRequest {
  question: string
  messages: ConversationMessage[]
}

export interface AnswerDraftResponse {
  content: string
}

export interface AnswerRecordResponse {
  id: string
  questionId?: string
  questionText?: string
  userAnswer?: string
  aiFollowUp?: string
  scoreTotal?: number
  scoreJson?: string
  improvementAdvice?: string
  betterAnswer?: string
  createdAt: string
}

export interface MockSessionResponse {
  id: string
  taskId: string
  userId?: string
  status: 'ACTIVE' | 'COMPLETED' | 'CANCELLED'
  currentQuestionId?: string
  startedAt: string
  endedAt?: string
  records: AnswerRecordResponse[]
  messages: ConversationMessage[]
}
