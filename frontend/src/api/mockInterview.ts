import { request } from './request'
import type {
  AnswerDraftResponse,
  ConversationMessage,
  ConversationMessageResponse,
} from '../types/mockInterview'

interface ApiResponse<T> {
  success: boolean
  data: T
  message: string
}

export async function generateNextQuestion(taskId: string, messages: ConversationMessage[]) {
  const response = await request.post<ApiResponse<ConversationMessageResponse>>(
    `/tasks/${taskId}/mock-interview/messages`,
    { messages },
  )
  return response.data.data
}

export async function generateAnswerDraft(taskId: string, question: string, messages: ConversationMessage[]) {
  const response = await request.post<ApiResponse<AnswerDraftResponse>>(
    `/tasks/${taskId}/mock-interview/answer-draft`,
    { question, messages },
  )
  return response.data.data
}
