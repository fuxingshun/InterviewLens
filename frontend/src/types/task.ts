export type TaskStatus = 'CREATED' | 'UPLOADED' | 'PARSING' | 'READY' | 'GENERATING' | 'COMPLETED' | 'FAILED'

export interface InterviewTask {
  id: string
  taskName: string
  status: TaskStatus
  progress: number
}
