import { request } from './request'
import type { InterviewReport } from '../types/report'

interface ApiResponse<T> {
  success: boolean
  data: T
  message: string
}

export async function generateMockSessionReport(sessionId: string) {
  const response = await request.post<ApiResponse<InterviewReport>>(`/mock-sessions/${sessionId}/report/generate`)
  return response.data.data
}

export async function getMockSessionReport(sessionId: string) {
  const response = await request.get<ApiResponse<InterviewReport>>(`/mock-sessions/${sessionId}/report`)
  return response.data.data
}
