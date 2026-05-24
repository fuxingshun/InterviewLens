import { request } from './request'
import type {
  AnswerDraftResponse,
  ConversationMessage,
  ConversationMessageResponse,
  MockSessionResponse,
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

export async function createMockSession(taskId: string) {
  const response = await request.post<ApiResponse<MockSessionResponse>>(`/tasks/${taskId}/mock-sessions`)
  return response.data.data
}

export async function getMockSession(sessionId: string) {
  const response = await request.get<ApiResponse<MockSessionResponse>>(`/mock-sessions/${sessionId}`)
  return response.data.data
}

export async function submitMockAnswer(sessionId: string, answer: string) {
  const response = await request.post<ApiResponse<MockSessionResponse>>(`/mock-sessions/${sessionId}/answers`, {
    answer,
  })
  return response.data.data
}

export async function endMockSession(sessionId: string) {
  const response = await request.post<ApiResponse<MockSessionResponse>>(`/mock-sessions/${sessionId}/end`)
  return response.data.data
}
