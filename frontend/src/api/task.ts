import { request } from './request'
import type { CreateTaskRequest, InterviewTask } from '../types/task'

interface ApiResponse<T> {
  success: boolean
  data: T
  message: string
}

export function getBackendHealth() {
  return request.get('/health')
}

export async function createTask(payload: CreateTaskRequest) {
  const response = await request.post<ApiResponse<InterviewTask>>('/tasks', payload)
  return response.data.data
}

export async function listTasks(limit = 10) {
  const response = await request.get<ApiResponse<InterviewTask[]>>('/tasks', { params: { limit } })
  return response.data.data
}

export async function getTask(taskId: string) {
  const response = await request.get<ApiResponse<InterviewTask>>(`/tasks/${taskId}`)
  return response.data.data
}
