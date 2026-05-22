export type QuestionType =
  | 'RESUME_DEEP_DIVE'
  | 'PROJECT'
  | 'SOURCE_CODE'
  | 'JAVA_BASIC'
  | 'DATABASE'
  | 'CACHE'
  | 'SYSTEM_DESIGN'
  | 'AI_APP'
  | 'AI_AGENT'
  | 'BEHAVIOR'

export interface InterviewQuestion {
  id: string
  title: string
  questionType: QuestionType
  difficulty: 'BASIC' | 'MEDIUM' | 'ADVANCED'
}
