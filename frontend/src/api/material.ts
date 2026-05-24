import { request } from './request'
import type { MaterialFile, MaterialType } from '../types/material'

interface ApiResponse<T> {
  success: boolean
  data: T
  message: string
}

export async function uploadMaterial(taskId: string, fileType: MaterialType, file: File) {
  const formData = new FormData()
  formData.append('fileType', fileType)
  formData.append('file', file)

  const response = await request.post<ApiResponse<MaterialFile>>(`/tasks/${taskId}/materials`, formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 120000,
  })
  return response.data.data
}

export async function uploadJdText(taskId: string, jdText: string) {
  const response = await request.post<ApiResponse<MaterialFile>>(`/tasks/${taskId}/materials/jd-text`, { jdText })
  return response.data.data
}

export async function listMaterials(taskId: string) {
  const response = await request.get<ApiResponse<MaterialFile[]>>(`/tasks/${taskId}/materials`)
  return response.data.data
}
