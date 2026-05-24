import { request } from './request'
import type { TaskParseResult, TaskProgress } from '../types/parse'

interface ApiResponse<T> {
  success: boolean
  data: T
  message: string
}

export async function parseTask(taskId: string) {
  const response = await request.post<ApiResponse<TaskProgress>>(`/tasks/${taskId}/parse`, undefined, {
    timeout: 120000,
  })
  return response.data.data
}

export async function getParseProgress(taskId: string) {
  const response = await request.get<ApiResponse<TaskProgress>>(`/tasks/${taskId}/parse-progress`)
  return response.data.data
}

export async function getParseResult(taskId: string) {
  const response = await request.get<ApiResponse<TaskParseResult>>(`/tasks/${taskId}/parse-result`)
  return response.data.data
}
