export interface ResumeParseResult {
  materialFileId: string
  rawText: string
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
  sourcePackages: SourcePackageParseResult[]
  parsedAt: string
}
