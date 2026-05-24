export interface ResumeParseResult {
  materialFileId: string
  rawText: string
}

export interface JdParseResult {
  materialFileId: string
  rawText: string
  summary: string
}

export interface SourcePackageParseResult {
  materialFileId: string
  projectName: string
  includedFileCount: number
  skippedFileCount: number
  directoryEntries: string[]
  riskItems: string[]
}

export interface TaskParseResult {
  taskId: string
  resume: ResumeParseResult
  jd?: JdParseResult | null
  sourcePackages: SourcePackageParseResult[]
  parsedAt: string
}

export interface TaskProgress {
  taskId: string
  status: 'CREATED' | 'UPLOADED' | 'PARSING' | 'READY' | 'GENERATING' | 'COMPLETED' | 'FAILED'
  progress: number
  stage: string
  message: string
  errorMessage?: string | null
  updatedAt: string
}
