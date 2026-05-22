export type MaterialType = 'RESUME' | 'SOURCE_ZIP' | 'JD'

export interface MaterialFile {
  id: string
  fileType: MaterialType
  originalName: string
  fileSize: number
}
