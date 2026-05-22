export interface MockSession {
  id: string
  taskId: string
  status: 'ACTIVE' | 'COMPLETED' | 'CANCELLED'
}
