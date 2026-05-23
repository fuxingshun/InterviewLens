export type MaterialType = 'RESUME' | 'SOURCE_ZIP' | 'JD'
export type ParseStatus = 'PENDING' | 'PARSING' | 'COMPLETED' | 'FAILED'

export interface MaterialFile {
  id: string
  taskId: string
  fileType: MaterialType
  originalName: string
  contentType: string
  fileSize: number
  checksum: string
  parseStatus: ParseStatus
  createdAt: string
}
