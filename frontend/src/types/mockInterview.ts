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
