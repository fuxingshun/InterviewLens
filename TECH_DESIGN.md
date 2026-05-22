# InterviewLens 技术设计文档

## 1. 技术栈选择

### 1.1 总体架构

InterviewLens MVP 采用前后端分离 + 单体后端模块化架构。第一阶段优先保证个人工具快速落地、功能闭环清晰、后续可演进，不引入微服务和复杂 SaaS 基础设施。

```mermaid
flowchart LR
    U["用户浏览器"] --> FE["Vue 3 前端"]
    FE --> API["Spring Boot API"]
    API --> DB["MySQL"]
    API --> R["Redis"]
    API --> FS["本地文件存储"]
    API --> AI["Spring AI / OpenAI-compatible 模型"]
    API --> KB["知识库 / 向量检索"]
```

### 1.2 前端技术栈

| 类别 | 选型 | 说明 |
| --- | --- | --- |
| 框架 | Vue 3 | 适合快速构建工作台式 Web 应用 |
| 语言 | TypeScript | 提升接口、表单、状态管理的类型约束 |
| 构建工具 | Vite | 启动快，生态成熟 |
| 路由 | Vue Router | 管理上传、解析、题库、模拟、报告、设置等页面 |
| 状态管理 | Pinia | 管理任务状态、用户配置、面试会话状态 |
| UI 组件 | Element Plus | 更适合后台/工具型界面，表单、表格、上传组件成熟 |
| HTTP | Axios | 统一封装 REST API、错误处理、认证头 |
| Markdown | markdown-it 或 equivalent | 渲染 AI 生成答案、报告、代码说明 |
| 代码高亮 | Shiki 或 highlight.js | 展示源码片段、配置片段、技术解释 |
| 图表 | ECharts | 报告页展示评分维度、能力雷达图、趋势图 |

前端核心职责：

- 材料上传、任务创建和状态展示。
- 简历、源码、JD 解析结果预览与修正。
- 题库筛选、题目详情、参考答案阅读。
- 逐题模拟面试、流式输出展示、评分反馈。
- 面试准备报告可视化。
- 模型配置和连接测试。

### 1.3 后端技术栈

| 类别 | 选型 | 说明 |
| --- | --- | --- |
| 语言 | Java 21 | 长期演进优先；如部署环境受限可降级 Java 17 |
| 构建工具 | Maven | 使用 `pom.xml` 管理依赖、插件、构建和测试生命周期 |
| 框架 | Spring Boot | 提供 Web、配置、校验、安全、任务调度等基础能力 |
| Web | Spring Web MVC | REST API、文件上传、SSE 流式响应 |
| 参数校验 | Spring Validation | 请求入参、配置项、上传限制校验 |
| 安全 | Spring Security | 登录认证、接口鉴权、敏感接口保护 |
| ORM | MyBatis-Plus | 与 MySQL 搭配，CRUD 和分页效率高 |
| AI 编排 | Spring AI | MVP 主选，负责模型调用、Prompt、结构化输出、RAG |
| Agent 扩展 | LangChain4j | 不在 MVP 同时引入，保留后续 Agent 编排扩展点 |
| 异步任务 | Spring Task + Redis 状态 | 处理文件解析、题库生成、报告生成等长任务 |
| 文档解析 | Apache Tika + PDFBox + docx4j | 解析 PDF、DOCX、TXT、Markdown 等材料 |
| 压缩包处理 | Java Zip API / Apache Commons Compress | 解压 `.zip` 并防止路径穿越 |

后端核心职责：

- 用户配置、模型配置和任务管理。
- 文件上传、存储、解压、过滤和解析。
- 简历结构化、源码摘要、JD 分析。
- Prompt 模板管理和上下文拼装。
- 调用大模型生成题库、答案、追问、评分和报告。
- 长任务进度管理和流式响应。
- 数据持久化、缓存、限流、安全审计。

### 1.4 数据库和中间件

| 类别 | 选型 | 说明 |
| --- | --- | --- |
| 主数据库 | MySQL 8.x | 保存任务、文件元数据、解析结果、题库、答案、会话、报告 |
| 缓存/状态 | Redis 7.x | 缓存任务进度、限流计数、热点生成结果、短期会话状态 |
| 文件存储 | 本地文件系统 | MVP 使用本地目录；后续可替换为 MinIO / OSS / S3-compatible |
| 向量存储 | MVP 先用 MySQL 文本片段表 | 后续可替换为 pgvector、Milvus、Qdrant 或 Elasticsearch |

### 1.5 模型接入

MVP 默认使用 OpenAI-compatible API：

- 支持配置 `baseUrl`、`apiKey`、`modelName`、`temperature`、`maxTokens`、`streaming`。
- 后端通过统一 `LlmClient` 抽象隔离具体模型供应商。
- Spring AI 作为默认实现层，后续可以增加 DeepSeek、通义千问、智谱、Kimi 等兼容服务。
- API Key 服务端加密保存，前端只显示掩码。

## 2. 项目结构

### 2.1 仓库结构

推荐采用单仓库前后端分离结构：

```text
InterviewLens/
  PRD.md
  TECH_DESIGN.md
  frontend/
    package.json
    vite.config.ts
    src/
  backend/
    pom.xml
    src/main/java/com/interviewlens/
    src/main/resources/
    src/test/java/com/interviewlens/
  storage/
    uploads/
    extracted/
    generated/
  docs/
```

说明：

- `frontend/` 存放 Vue 3 前端。
- `backend/` 存放 Spring Boot 后端。
- `storage/` 是本地开发文件存储目录，生产环境应替换为对象存储或独立挂载目录。
- `docs/` 存放后续接口文档、Prompt 设计、部署说明等文档。

### 2.2 前端代码组织

```text
frontend/src/
  api/
    request.ts
    material.ts
    task.ts
    question.ts
    interview.ts
    report.ts
    modelConfig.ts
  assets/
  components/
    upload/
    question/
    interview/
    report/
    common/
  layouts/
    AppLayout.vue
  router/
    index.ts
  stores/
    taskStore.ts
    interviewStore.ts
    userConfigStore.ts
  types/
    material.ts
    task.ts
    question.ts
    interview.ts
    report.ts
  views/
    UploadCenter.vue
    ParseProgress.vue
    Workspace.vue
    QuestionDetail.vue
    MockInterview.vue
    Report.vue
    Settings.vue
  utils/
    sse.ts
    file.ts
    format.ts
```

组织原则：

- `api/` 只负责请求封装，不写页面逻辑。
- `stores/` 保存跨页面状态，例如当前任务、模拟会话、模型配置。
- `views/` 对应 PRD 中的主要页面。
- `components/` 放可复用业务组件，例如上传卡片、题目列表、评分卡、报告图表。
- `types/` 与后端 DTO 保持字段语义一致。

### 2.3 后端代码组织

```text
backend/
  pom.xml
  src/main/java/com/interviewlens/
    InterviewLensApplication.java
    common/
      api/
      error/
      pagination/
      constants/
      util/
    config/
      WebConfig.java
      SecurityConfig.java
      MybatisPlusConfig.java
      StorageProperties.java
      LlmProperties.java
    controller/
      AuthController.java
      UserProfileController.java
      ModelConfigController.java
      MaterialController.java
      InterviewTaskController.java
      QuestionController.java
      AnswerController.java
      MockInterviewController.java
      ReportController.java
    service/
      AuthService.java
      UserProfileService.java
      ModelConfigService.java
      MaterialService.java
      FileStorageService.java
      ResumeParserService.java
      SourcePackageParserService.java
      JdParserService.java
      InterviewTaskService.java
      TaskProgressService.java
      KnowledgeChunkService.java
      ProjectSummaryService.java
      QuestionService.java
      QuestionGenerationService.java
      AnswerGenerationService.java
      MockInterviewService.java
      ScoringService.java
      ReportService.java
      impl/
        AuthServiceImpl.java
        UserProfileServiceImpl.java
        ModelConfigServiceImpl.java
        MaterialServiceImpl.java
        InterviewTaskServiceImpl.java
        QuestionServiceImpl.java
        MockInterviewServiceImpl.java
        ReportServiceImpl.java
    mapper/
      UserMapper.java
      ModelConfigMapper.java
      InterviewTaskMapper.java
      MaterialFileMapper.java
      ResumeProfileMapper.java
      JdProfileMapper.java
      SourcePackageMapper.java
      KnowledgeChunkMapper.java
      InterviewQuestionMapper.java
      ReferenceAnswerMapper.java
      MockSessionMapper.java
      AnswerRecordMapper.java
      InterviewReportMapper.java
    entity/
      User.java
      ModelConfig.java
      InterviewTask.java
      MaterialFile.java
      ResumeProfile.java
      JdProfile.java
      SourcePackage.java
      KnowledgeChunk.java
      InterviewQuestion.java
      ReferenceAnswer.java
      MockSession.java
      AnswerRecord.java
      InterviewReport.java
    dto/
      request/
      response/
      llm/
    enums/
      TargetRole.java
      FileType.java
      TaskStatus.java
      QuestionType.java
      Difficulty.java
      SourceBasis.java
      SessionStatus.java
    security/
      JwtService.java
      ApiKeyCryptoService.java
    llm/
      LlmClient.java
      SpringAiLlmClient.java
      PromptTemplateService.java
      StructuredOutputService.java
      RagContextBuilder.java
    parser/
      SensitiveFileDetector.java
      SourceFileFilter.java
    storage/
      LocalFileStorageClient.java
  src/main/resources/
    application.yml
    mapper/
      UserMapper.xml
      InterviewTaskMapper.xml
      InterviewQuestionMapper.xml
    prompts/
      resume-parse.md
      source-summary.md
      question-generate.md
      answer-generate.md
      interview-score.md
      report-generate.md
  src/test/java/com/interviewlens/
```

组织原则：

- 后端采用经典横向分层结构：`controller`、`service`、`mapper`、`entity`、`dto`。
- `controller` 只处理 HTTP 入参、鉴权上下文、响应包装和基础校验，不承载业务流程。
- `service` 承载业务编排、事务边界、文件解析、AI 调用和跨表逻辑。
- `mapper` 只负责 MySQL 数据访问，优先使用 MyBatis-Plus BaseMapper，复杂 SQL 放在 `resources/mapper/*.xml`。
- `entity` 与数据库表结构对应，`dto` 与前端接口和 LLM 结构化输入输出对应。
- `llm/` 只暴露统一模型调用能力，业务模块不能直接依赖具体模型供应商 SDK。
- `parser/` 负责把非结构化材料转为结构化数据，不直接生成面试题。
- 项目摘要和知识片段管理放在 `service` 层的 `KnowledgeChunkService`、`ProjectSummaryService` 中，为题库和答案生成提供上下文。

### 2.4 后端分层约定

后端固定采用 Controller -> Service -> Mapper 的经典调用链。以题库为例：

```text
controller/
  QuestionController.java
service/
  QuestionService.java
  QuestionGenerationService.java
  impl/
    QuestionServiceImpl.java
mapper/
  InterviewQuestionMapper.java
entity/
  InterviewQuestion.java
dto/
  request/
    QuestionGenerateRequest.java
    QuestionQueryRequest.java
  response/
    QuestionDetailResponse.java
```

依赖方向：

```text
Controller -> Service -> Mapper
Service -> LlmClient / FileStorageService / TaskProgressService
Mapper -> MySQL
TaskProgressService -> Redis
```

禁止方向：

- Controller 直接访问 Mapper。
- Controller 直接拼 Prompt。
- 业务模块直接读取上传文件原始路径。
- 前端直接访问文件存储目录。

## 3. 数据模型

### 3.1 核心实体关系

```mermaid
erDiagram
    users ||--o{ model_configs : owns
    users ||--o{ interview_tasks : creates
    interview_tasks ||--o{ material_files : contains
    interview_tasks ||--o{ resume_profiles : parses
    interview_tasks ||--o{ jd_profiles : parses
    interview_tasks ||--o{ source_packages : parses
    interview_tasks ||--o{ knowledge_chunks : produces
    interview_tasks ||--o{ interview_questions : generates
    interview_questions ||--o{ reference_answers : has
    interview_tasks ||--o{ mock_sessions : starts
    mock_sessions ||--o{ answer_records : records
    interview_tasks ||--o{ interview_reports : generates
```

### 3.2 表设计草案

#### users

保存个人用户基础信息。MVP 可只支持单用户，但仍保留用户表，避免后续扩展困难。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| username | varchar | 登录名 |
| password_hash | varchar | 密码哈希 |
| display_name | varchar | 展示名 |
| role | varchar | 用户角色 |
| status | varchar | 状态 |
| created_at | datetime | 创建时间 |
| updated_at | datetime | 更新时间 |

#### model_configs

保存模型接入配置。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| user_id | bigint | 用户 ID |
| provider_type | varchar | `OPENAI_COMPATIBLE` |
| base_url | varchar | 模型 API 地址 |
| api_key_cipher | text | 加密后的 API Key |
| model_name | varchar | 模型名称 |
| temperature | decimal | 温度参数 |
| max_tokens | int | 最大输出长度 |
| streaming_enabled | boolean | 是否启用流式输出 |
| is_default | boolean | 是否默认配置 |
| created_at | datetime | 创建时间 |
| updated_at | datetime | 更新时间 |

#### interview_tasks

保存一次面试准备任务。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| user_id | bigint | 用户 ID |
| task_name | varchar | 任务名称 |
| target_role | varchar | Java 后端、AI 应用、AI Agent、综合 |
| status | varchar | `CREATED`、`PARSING`、`READY`、`GENERATING`、`COMPLETED`、`FAILED` |
| progress | int | 0-100 |
| error_message | text | 失败原因 |
| created_at | datetime | 创建时间 |
| updated_at | datetime | 更新时间 |

#### material_files

保存上传文件元数据。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| task_id | bigint | 任务 ID |
| file_type | varchar | `RESUME`、`SOURCE_ZIP`、`JD` |
| original_name | varchar | 原始文件名 |
| storage_path | varchar | 服务端存储路径 |
| content_type | varchar | MIME 类型 |
| file_size | bigint | 文件大小 |
| checksum | varchar | 文件校验值 |
| parse_status | varchar | 解析状态 |
| created_at | datetime | 创建时间 |

#### resume_profiles

保存简历解析结果。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| task_id | bigint | 任务 ID |
| raw_text | longtext | 简历文本 |
| structured_json | json | 结构化简历 |
| corrected_json | json | 用户修正后的结构化结果 |
| tech_keywords | json | 技术关键词 |
| project_keywords | json | 项目关键词 |
| created_at | datetime | 创建时间 |
| updated_at | datetime | 更新时间 |

#### jd_profiles

保存 JD 解析和匹配结果。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| task_id | bigint | 任务 ID |
| raw_text | longtext | JD 原文 |
| structured_json | json | 结构化 JD |
| match_summary | text | 匹配摘要 |
| match_score | int | 匹配分 |
| gap_items_json | json | 能力缺口 |
| created_at | datetime | 创建时间 |

#### source_packages

保存源码包解析结果。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| task_id | bigint | 任务 ID |
| material_file_id | bigint | 源码包文件 ID |
| project_name | varchar | 项目名 |
| tech_stack_json | json | 技术栈 |
| directory_summary_json | json | 目录摘要 |
| module_summary_json | json | 模块摘要 |
| risk_summary_json | json | 敏感文件或安全风险摘要 |
| created_at | datetime | 创建时间 |

#### knowledge_chunks

保存可检索的项目知识片段和内置技术知识片段。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| task_id | bigint | 任务 ID，可为空 |
| source_type | varchar | `RESUME`、`SOURCE_CODE`、`JD`、`BUILT_IN` |
| title | varchar | 片段标题 |
| content | text | 片段内容 |
| metadata_json | json | 来源文件、模块、行号等元数据 |
| embedding | blob/text | MVP 可为空，后续存向量 |
| created_at | datetime | 创建时间 |

#### interview_questions

保存生成的面试题。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| task_id | bigint | 任务 ID |
| title | varchar | 题目标题 |
| question_text | text | 问题正文 |
| question_type | varchar | 简历、项目、源码、八股文、系统设计、AI、行为面试等 |
| difficulty | varchar | `BASIC`、`MEDIUM`、`ADVANCED` |
| source_basis | varchar | 简历、源码、JD、知识库 |
| competency_points_json | json | 考察点 |
| follow_up_directions_json | json | 追问方向 |
| priority | varchar | `P0`、`P1`、`P2` |
| status | varchar | 准备状态 |
| created_at | datetime | 创建时间 |

#### reference_answers

保存参考答案。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| question_id | bigint | 题目 ID |
| answer_type | varchar | `STAR`、`TECHNICAL`、`MIXED` |
| direct_answer | text | 面试可直接回答版本 |
| detail_answer | longtext | 补充理解版本 |
| project_relation | text | 与项目源码或经历的关联 |
| caveats | text | 注意事项和常见坑 |
| created_at | datetime | 创建时间 |
| updated_at | datetime | 更新时间 |

#### mock_sessions

保存一次逐题模拟会话。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| task_id | bigint | 任务 ID |
| user_id | bigint | 用户 ID |
| status | varchar | `ACTIVE`、`COMPLETED`、`CANCELLED` |
| current_question_id | bigint | 当前题目 ID |
| started_at | datetime | 开始时间 |
| ended_at | datetime | 结束时间 |

#### answer_records

保存用户作答、追问、评分和建议。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| session_id | bigint | 会话 ID |
| question_id | bigint | 题目 ID |
| user_answer | longtext | 用户回答 |
| ai_follow_up | text | AI 追问 |
| score_total | int | 总分 |
| score_json | json | 分维度评分 |
| improvement_advice | text | 改进建议 |
| better_answer | longtext | 优化回答 |
| created_at | datetime | 创建时间 |

#### interview_reports

保存面试准备报告。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | bigint | 主键 |
| task_id | bigint | 任务 ID |
| overall_score | int | 总体评分 |
| dimension_scores_json | json | 维度评分 |
| high_risk_questions_json | json | 高风险问题 |
| weakness_summary | text | 短板总结 |
| review_plan | text | 复习计划 |
| report_markdown | longtext | 报告正文 |
| created_at | datetime | 创建时间 |

### 3.3 关键枚举

| 枚举 | 值 |
| --- | --- |
| TargetRole | `JAVA_BACKEND`、`AI_APPLICATION`、`AI_AGENT`、`GENERAL` |
| FileType | `RESUME`、`SOURCE_ZIP`、`JD` |
| TaskStatus | `CREATED`、`UPLOADED`、`PARSING`、`READY`、`GENERATING`、`COMPLETED`、`FAILED` |
| QuestionType | `RESUME_DEEP_DIVE`、`PROJECT`、`SOURCE_CODE`、`JAVA_BASIC`、`DATABASE`、`CACHE`、`SYSTEM_DESIGN`、`AI_APP`、`AI_AGENT`、`BEHAVIOR` |
| Difficulty | `BASIC`、`MEDIUM`、`ADVANCED` |
| SourceBasis | `RESUME`、`SOURCE_CODE`、`JD`、`KNOWLEDGE_BASE` |
| SessionStatus | `ACTIVE`、`COMPLETED`、`CANCELLED` |

## 4. 关键技术点

### 4.1 文件上传和源码包安全

技术难点：

- 文件类型不能只依赖后缀，应结合 MIME、文件头和白名单校验。
- `.zip` 解压必须防止 Zip Slip，解压后的真实路径必须在目标目录内。
- 源码包可能很大，不能一次性把所有文件读入内存。
- 需要过滤二进制文件、依赖目录、构建产物、IDE 目录和敏感文件。

设计要求：

- 上传文件先落到隔离目录，再进入解析流程。
- 每个文件保存 checksum，避免重复解析。
- 源码解析设置最大文件数、最大单文件大小、最大总解压大小。
- 敏感文件只记录风险类型，不保存原始敏感内容到摘要和日志。

### 4.2 文档解析和结构化抽取

技术难点：

- PDF、DOCX、Markdown、TXT 的文本质量不同。
- 简历格式不统一，需要容错。
- LLM 结构化输出可能缺字段、格式不稳定。

设计要求：

- 基础文本提取和 LLM 结构化抽取分两步。
- 结构化抽取使用 JSON Schema 或强约束 Prompt。
- 解析结果必须允许用户手动修正。
- 后续题库生成优先使用用户修正后的结构化结果。

### 4.3 源码摘要和上下文压缩

技术难点：

- 源码包上下文可能远超模型上下文窗口。
- 面试题需要结合项目，但不能把源码全文塞进 Prompt。
- 不同技术栈项目结构差异较大。

设计要求：

- 先做规则层扫描：目录树、依赖文件、入口文件、配置文件、核心类名。
- 再按模块生成摘要：Controller、Service、Repository、Agent、Tool、Prompt、Workflow 等。
- 每个模块摘要控制长度，并保存为 `knowledge_chunks`。
- 生成题目时按目标题型检索相关知识片段，而不是传入全部源码。

### 4.4 LLM 调用和 Prompt 管理

技术难点：

- 题库、答案、追问、评分、报告属于不同任务，Prompt 不能混在业务代码中。
- AI 输出不稳定，需要可重试、可追踪、可降级。
- 模型供应商可能切换，不能绑定单一 SDK。

设计要求：

- 使用统一 `LlmClient`，业务层只依赖内部接口。
- Prompt 模板独立存放，可按任务类型版本化。
- 对结构化输出做服务端校验，失败时自动重试一次。
- 记录模型调用耗时、token 消耗、模型名称、失败原因。
- 生成内容统一标记为 AI 生成，仅供参考。

### 4.5 流式输出

技术难点：

- 答案生成、评分建议、报告生成耗时较长。
- 前端需要边生成边展示，同时处理取消、失败和重试。

设计要求：

- 后端优先使用 SSE 对外提供流式响应。
- 前端封装统一 `sse.ts`，支持连接、消息追加、错误处理、关闭。
- 长文本生成完成后再持久化最终结果。
- 断线时前端提示用户重试，不默认重复提交作答。

### 4.6 异步任务和进度管理

技术难点：

- 文件解析、源码摘要、题库生成、报告生成都可能超过普通 HTTP 请求时长。
- 用户需要知道任务进度和失败原因。

设计要求：

- 创建任务后立即返回 `taskId`。
- 后端异步执行解析和生成流程。
- Redis 保存短期任务进度，MySQL 保存最终状态。
- 前端轮询或订阅任务进度。
- 每个阶段失败都要写入可理解错误信息。

### 4.7 RAG 和知识库

技术难点：

- 需要把简历、源码、JD、内置八股文知识组合成适合当前问题的上下文。
- MVP 不宜过早引入复杂向量数据库。

设计要求：

- MVP 先使用关键词、题型、来源类型进行轻量检索。
- `knowledge_chunks` 统一保存项目知识和内置技术知识。
- 后续切换向量库时，只替换检索实现，不改变题库和答案生成接口。
- 联网搜索增强放到后续版本，必须带来源引用和可信度过滤。

### 4.8 数据安全和隐私

技术难点：

- 简历、源码、JD、API Key 都是敏感数据。
- 第三方模型调用会把材料发送给外部服务。

设计要求：

- API Key 加密存储，前端永不回显完整密钥。
- 日志中不打印简历全文、源码全文、API Key、token、password。
- 删除任务时同步删除数据库记录和关联文件。
- 调用第三方模型前在页面提示用户数据会发送到模型服务商。
- 生产环境必须启用 HTTPS。

### 4.9 评分一致性

技术难点：

- 同一回答多次评分可能不稳定。
- 分数如果只有总分，用户很难知道如何改进。

设计要求：

- 评分维度固定：完整度、技术准确性、项目一致性、表达结构、业务理解、深度、JD 匹配度。
- 每个维度必须有分数和一句解释。
- 评分 Prompt 使用固定 Rubric。
- 报告页基于结构化评分聚合，不只依赖大模型自由总结。

### 4.10 可观测性和排错

技术难点：

- AI 生成失败原因复杂，可能来自网络、限流、模型输出格式、文件解析失败。

设计要求：

- 每次长任务生成唯一 traceId。
- 关键阶段记录事件：上传、解析、摘要、题库生成、答案生成、模拟评分、报告生成。
- LLM 调用记录模型、耗时、输入输出 token、成功/失败状态。
- 前端错误提示使用用户能理解的文案，后端日志保留技术细节。

## 5. 主要业务流程

### 5.1 创建面试准备任务

1. 用户在上传中心提交简历、源码包和可选 JD。
2. 后端校验文件类型、大小和数量。
3. 后端保存文件元数据和本地文件。
4. 后端创建 `interview_tasks` 记录。
5. 后端异步启动解析任务。
6. 前端进入解析进度页展示状态。

### 5.2 解析材料并生成知识摘要

1. 简历解析服务提取文本并生成结构化简历。
2. 源码解析服务解压、过滤、扫描目录和关键文件。
3. JD 解析服务提取岗位要求和技能点。
4. 项目摘要服务生成模块摘要和技术风险摘要。
5. 知识片段写入 `knowledge_chunks`。
6. 任务状态更新为 `READY`。

### 5.3 生成题库和答案

1. 用户在工作台发起题库生成。
2. 系统按目标岗位、简历、源码、JD、知识片段拼装上下文。
3. LLM 生成结构化题目列表。
4. 服务端校验题目字段并入库。
5. 系统为高优先级题目生成参考答案。
6. 前端展示题库、答案和准备优先级。

### 5.4 逐题模拟和报告

1. 用户选择题目进入模拟会话。
2. 用户提交回答。
3. 系统根据题目、参考答案、用户回答和上下文生成评分、追问、建议。
4. 作答记录保存到 `answer_records`。
5. 用户结束模拟后生成 `interview_reports`。
6. 报告页展示总分、短板、高风险问题和复习计划。

## 6. 外部接口能力草案

接口路径可在实现阶段微调，但能力边界保持稳定。

| 能力 | 方法和路径草案 | 说明 |
| --- | --- | --- |
| 创建任务 | `POST /api/tasks` | 创建面试准备任务 |
| 上传材料 | `POST /api/tasks/{taskId}/materials` | 上传简历、源码包、JD |
| 查询任务 | `GET /api/tasks/{taskId}` | 查询任务状态和进度 |
| 查看解析结果 | `GET /api/tasks/{taskId}/parse-result` | 返回简历、源码、JD 摘要 |
| 生成题库 | `POST /api/tasks/{taskId}/questions/generate` | 异步生成题库 |
| 查询题库 | `GET /api/tasks/{taskId}/questions` | 支持类型、难度、来源筛选 |
| 生成答案 | `POST /api/questions/{questionId}/answer/generate` | 生成或重新生成参考答案 |
| 创建模拟会话 | `POST /api/tasks/{taskId}/mock-sessions` | 开始逐题模拟 |
| 提交回答 | `POST /api/mock-sessions/{sessionId}/answers` | 返回评分、追问、建议 |
| 生成报告 | `POST /api/tasks/{taskId}/report/generate` | 生成面试准备报告 |
| 查询报告 | `GET /api/tasks/{taskId}/report` | 查看报告 |
| 保存模型配置 | `POST /api/model-configs` | 保存模型配置 |
| 测试模型连接 | `POST /api/model-configs/test` | 校验 baseUrl、apiKey、modelName |

流式输出接口：

- `GET /api/stream/tasks/{taskId}`：订阅任务进度。
- `GET /api/stream/questions/{questionId}/answer`：订阅答案生成。
- `GET /api/stream/reports/{reportId}`：订阅报告生成。

## 7. 实施优先级建议

### 7.1 第一阶段：基础闭环

- 初始化前后端工程。
- 完成登录或单用户访问保护。
- 完成模型配置和连接测试。
- 完成文件上传和任务创建。
- 完成简历/JD 文本解析。
- 完成基础题库生成和参考答案生成。

### 7.2 第二阶段：项目源码能力

- 完成 `.zip` 安全解压和源码过滤。
- 完成目录结构、依赖文件、核心模块摘要。
- 将项目摘要接入题库和答案生成。
- 增加源码关联说明。

### 7.3 第三阶段：模拟和报告

- 完成逐题模拟会话。
- 完成分维度评分和追问。
- 完成报告生成和报告页。
- 增加历史任务查看。

### 7.4 第四阶段：增强能力

- 增加内置知识库维护。
- 增加联网搜索增强和来源引用。
- 增加导出 Markdown/PDF。
- 增加 Agent 多角色面试官。

## 8. 参考文档

- Spring Boot Documentation: https://docs.spring.io/spring-boot/3.5/documentation.html
- Spring AI Reference: https://docs.spring.io/spring-ai/reference/
- Spring AI ChatClient: https://docs.spring.io/spring-ai/reference/api/chatclient.html
- LangChain4j Documentation: https://docs.langchain4j.dev/
- Vue TypeScript Guide: https://vuejs.org/guide/typescript/overview
- MySQL 8.4 Reference Manual: https://dev.mysql.com/doc/refman/8.4/en/
- Redis Documentation: https://redis.io/docs/latest/

> 说明：本次生成时按项目要求尝试使用 Context7 获取 Spring Boot、Vue、Spring AI 当前文档，但 Context7 MCP 返回传输反序列化错误。因此本文档保留官方文档链接，后续正式开发前应再次校验具体版本和 API 用法。
