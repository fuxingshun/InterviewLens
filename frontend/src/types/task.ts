export type TaskStatus = 'CREATED' | 'UPLOADED' | 'PARSING' | 'READY' | 'GENERATING' | 'COMPLETED' | 'FAILED'
export type TargetRole = 'JAVA_BACKEND' | 'AI_APPLICATION' | 'AI_AGENT' | 'GENERAL'

export interface InterviewTask {
  id: string
  taskName: string
  targetRole: TargetRole
  status: TaskStatus
  progress: number
  errorMessage?: string | null
  latestReportId?: string | null
  latestReportSessionId?: string | null
  latestReportScore?: number | null
  latestReportCreatedAt?: string | null
  createdAt: string
  updatedAt: string
}

export interface CreateTaskRequest {
  taskName: string
  targetRole: TargetRole
}
