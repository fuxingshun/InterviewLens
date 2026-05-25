import { request } from './request'
import type {
  QuestionBankGenerationJob,
  QuestionBankGroup,
  QuestionDetail,
  QuestionGenerateOptions,
  QuestionSummary,
  ReferenceAnswer,
} from '../types/question'

interface ApiResponse<T> {
  success: boolean
  data: T
  message: string
}

export async function generateQuestions(taskId: string, options: QuestionGenerateOptions = {}) {
  const response = await request.post<ApiResponse<QuestionSummary[]>>(
    `/tasks/${taskId}/questions/generate`,
    options,
  )
  return response.data.data
}

export async function generateQuestionBank(taskId: string, options: QuestionGenerateOptions = {}) {
  const response = await request.post<ApiResponse<QuestionBankGroup[]>>(
    `/tasks/${taskId}/question-bank/generate`,
    options,
  )
  return response.data.data
}

export async function startQuestionBankGeneration(taskId: string, options: QuestionGenerateOptions = {}) {
  const response = await request.post<ApiResponse<QuestionBankGenerationJob>>(
    `/tasks/${taskId}/question-bank/generation-jobs`,
    options,
  )
  return response.data.data
}

export function openQuestionBankGenerationStream(taskId: string, jobId: string) {
  const baseUrl = request.defaults.baseURL ?? '/api'
  const normalizedBase = baseUrl.endsWith('/') ? baseUrl.slice(0, -1) : baseUrl
  return new EventSource(`${normalizedBase}/tasks/${taskId}/question-bank/generation-stream/${jobId}`)
}

export function questionBankMarkdownDownloadUrl(taskId: string, jobId: string) {
  const baseUrl = request.defaults.baseURL ?? '/api'
  const normalizedBase = baseUrl.endsWith('/') ? baseUrl.slice(0, -1) : baseUrl
  return `${normalizedBase}/tasks/${taskId}/question-bank/markdown-download/${jobId}`
}

export async function getQuestionBank(taskId: string) {
  const response = await request.get<ApiResponse<QuestionBankGroup[]>>(`/tasks/${taskId}/question-bank`)
  return response.data.data
}

export async function listQuestions(taskId: string) {
  const response = await request.get<ApiResponse<QuestionSummary[]>>(`/tasks/${taskId}/questions`)
  return response.data.data
}

export async function getQuestion(questionId: string) {
  const response = await request.get<ApiResponse<QuestionDetail>>(`/questions/${questionId}`)
  return response.data.data
}

export async function generateAnswer(questionId: string) {
  const response = await request.post<ApiResponse<ReferenceAnswer>>(`/questions/${questionId}/answer/generate`)
  return response.data.data
}
