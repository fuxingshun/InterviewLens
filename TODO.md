# TODO

## 当前项目状态快照

更新时间：2026-05-25

### 已有基础

- 前端工程已初始化：Vue 3、TypeScript、Vite、Vue Router、Pinia、Element Plus、Axios、Markdown 渲染依赖已接入。
- 后端工程已初始化：Java 21、Spring Boot、Spring Web MVC、Validation、Security、Redis、MyBatis-Plus、Spring AI、Tika。
- 已有基础 API：
  - `POST /api/tasks` 创建面试准备任务。
  - `GET /api/tasks` 查询最近面试准备任务，用于主页找回历史题库入口。
  - `GET /api/tasks/{taskId}` 查询任务状态。
  - `POST /api/tasks/{taskId}/materials` 上传简历、源码 zip、JD 文件。
  - `GET /api/tasks/{taskId}/materials` 查询上传材料。
  - `POST /api/tasks/{taskId}/parse` 解析材料。
  - `GET /api/tasks/{taskId}/parse-result` 查询解析结果。
  - `POST /api/tasks/{taskId}/mock-interview/messages` 生成模拟面试下一问。
  - `POST /api/tasks/{taskId}/mock-interview/answer-draft` 生成当前问题参考回答。
- 已有基础页面：
  - `UploadCenter.vue`：上传简历、源码包、填写岗位信息，并进入模拟面试。
  - `MockInterview.vue`：文本式 1v1 问答、自动生成参考回答、Markdown 渲染 AI 输出。
- 已有安全基础：
  - 简历/JD 文件大小和扩展名限制。
  - 源码 zip 后缀和文件头校验。
  - zip 解压路径穿越防护、敏感文件/目录跳过相关测试已存在。
- 已有测试覆盖：
  - CORS。
  - 材料上传。
  - 材料解析。
  - 数据持久化集成测试。
  - mock 面试提问和答案生成。
  - 重复生成题目的回归测试。

### 主要缺口

- 当前任务、材料元数据、简历解析结果、源码包扫描结果、题库和参考答案已接入 MySQL 持久化；后续 mock session、作答记录和报告还需要在对应功能开发时接入真实业务写入。
- 核心业务表结构和 MyBatis-Plus Mapper 已落地，复杂查询 XML 暂未需要。
- JD 文本输入已接入上传流程，会通过 `POST /api/tasks/{taskId}/materials/jd-text` 保存为 `JD` 材料，并在解析时写入 `jd_profiles`。
- 题库生成、参考答案生成已从模拟面试中抽离为平级独立功能。当前用户侧独立题库页已改为“生成 Markdown 文件并下载”：默认一次生成 15 道针对简历、源码摘要和可选 JD 的问题与参考答案，页面只显示圆圈 loading 和下载入口，不再在网站内展示题目和答案正文。旧的结构化题库/答案入库接口仍保留兼容，后端仍具备 `interview_questions` 和 `reference_answers` 的逐题持久化能力。
- Markdown 题库生成使用新的快速链路：单次 LLM 调用直接生成完整 Markdown，格式不合格时最多修复 1 次；服务端会兼容 `Q1`、`Question 1`、“答案：”“参考回答：”等模型常见格式偏差，并在保存前补齐标准标题、参考答案标记和总结，避免可用内容因轻微格式差异被直接丢弃；生成文件保存到 `storage/generated/{taskId}/`，通过下载接口返回 `.md` 文件。当前题库、参考答案和文本 1v1 模拟面试提问/answer draft 已增加聚焦简历上下文，只围绕专业技能、技术栈、工作/实习经历、项目经历、主要职责、源码摘要和 JD 技能/职责匹配点展开，排除教育、获奖、证书、校园和个人信息类内容；出题和 mock 面试推进已调整为专业技能优先，再关联项目/工作难点、设计取舍和具体实现。
- 参考答案生成和 mock answer draft 已要求输出 2 到 4 个短段落；Markdown 题库文件会按分类标题、连续问题编号、参考答案和总结组织，格式接近可直接复习的文档。
- 独立题库生成已接入任务级 SSE：前端创建后台生成 job 后通过 EventSource 接收阶段和进度，生成完成后返回 Markdown 下载 URL。
- 文本 mock 面试已接入后端 `mock_sessions` 和 `answer_records`：创建会话、提交回答、恢复会话、结束会话已落库；完整历史列表仍待后续任务实现。
- 按简历顺序推进题目已补齐到条目级和会话推进级：简历解析会为工作经历/项目经历保存有序 `items[]`，mock 面试会基于历史回答推导当前简历主题、追问轮次和是否需要继续追问。
- 文本 mock 面试已支持点击“结束面试”后统一评分并生成报告：报告生成会批量评分本场回答，回填 `answer_records` 的评分、建议和优化回答，并写入 `interview_reports`；当前已增加模型评分/报告 JSON 解析失败时的服务端兜底，首页最近任务会在已有报告时显示报告入口，前端已新增报告页。
- 题库生成已提供任务级 SSE 进度流；模型 token 级流式输出、报告生成流式输出和 mock 面试流式输出尚未实现。
- 模型配置 API 和设置页仍是占位，API Key 加密存储还未实现。
- 前端路由已包含上传页、解析进度页、独立题库页、题目详情页、模拟面试页和报告页；主页已接入最近任务列表，可从历史任务回到独立题库、解析结果、模拟面试或已生成报告；PRD 中的设置页尚未落地。

## P0 - 先补齐 MVP 闭环

### 1. 数据持久化

- [x] 建立 MySQL 表结构，优先覆盖：
  - `users`
  - `model_configs`
  - `interview_tasks`
  - `material_files`
  - `resume_profiles`
  - `jd_profiles`
  - `source_packages`
  - `knowledge_chunks`
  - `interview_questions`
  - `reference_answers`
  - `mock_sessions`
  - `answer_records`
  - `interview_reports`
- [x] 增加 MyBatis-Plus Mapper；当前查询可由 `BaseMapper` 覆盖，暂不需要 XML。
- [x] 将 `InMemoryInterviewTaskService` 替换为数据库实现。
- [x] 将材料元数据和解析结果落库，避免服务重启后任务丢失。
- [x] 为 `task_id`、`user_id`、`status`、`question_type` 建索引。

### 2. 材料解析和任务状态

- [x] 将 `parseTask` 改为异步长任务；`POST /api/tasks/{taskId}/parse` 现在启动后台解析并立即返回进度状态。
- [x] 增加任务进度接口；当前采用 `GET /api/tasks/{taskId}/parse-progress` 轮询，SSE 留到后续流式生成统一设计。
- [x] 将 Redis 用于短期任务进度，MySQL 保存最终状态；本地/测试环境 Redis 不可用时有进程内快照兜底。
- [x] 接入 JD 文本/文件解析，前端 `jdText` 会提交为 `JD` 材料，解析后写入 `jd_profiles`，并进入 mock prompt 材料上下文。
- [x] 增加解析结果预览页，支持查看简历文本、源码摘要、JD 摘要和风险提示。

### 3. 独立题库和答案生成功能

用户想法：当前生成模拟面试题以及相应回答应抽离成另一个功能。

- [x] 新增 `QuestionGenerationService`，专门生成结构化题库；当前默认每批生成 3 道，并基于已有题库继续追加。
- [x] 新增 `AnswerGenerationService`，专门为题目生成参考答案。
- [x] 新增接口草案：
  - `POST /api/tasks/{taskId}/questions/generate`
  - `GET /api/tasks/{taskId}/questions`
  - `GET /api/questions/{questionId}`
  - `POST /api/questions/{questionId}/answer/generate`
  - `POST /api/tasks/{taskId}/question-bank/generate`
  - `GET /api/tasks/{taskId}/question-bank`
- [x] 题目字段至少包含：题目正文、题型、难度、来源依据、考察点、追问方向、优先级、简历顺序位置。
- [x] 答案字段至少包含：面试口语版、详细理解版、项目关联、常见坑点。
- [x] 前端新增独立题库页和题目详情页；解析完成后“生成独立题库”和“进入模拟面试”为平级入口。
- [x] 主页新增最近任务入口，避免误退回主页后找不到已生成题库。
- [x] 独立题库用户侧已改为生成 Markdown 文件并下载；页面不再展示“问题 N + 参考答案”正文，旧结构化列表接口保留兼容。
- [x] 独立题库列表只展示面试口语版 `directAnswer`；后端会清理模型 JSON 外壳和历史脏答案，避免用户看到结构化 JSON 字段。
- [x] 后端会清理历史答案中的 `[内容已截断]` 标记；用户可见答案保存时不再追加截断提示。
- [x] 题库、答案生成和文本 1v1 模拟面试提问/answer draft 已聚焦专业技能、项目相关经历和主要工作职责；服务端 prompt 上下文会过滤教育经历、获奖经历、证书、校园经历、个人信息等低相关内容，并在系统 prompt 中明确禁止围绕这些内容出题或作答。
- [x] 出题顺序已改为专业技能优先，再把技能落到项目/工作解决的问题、难点、设计取舍、具体实现和风险优化，避免直接跳过专业技能板块从项目经历开始问。
- [x] 参考答案和 mock answer draft 已约束为 2 到 4 个短段落；Markdown 题库文件按分类标题、问题编号、参考答案和总结输出。
- [x] 专业技能识别已兼容 PDF 解析后的组合标题和技能区小标题，例如 `专业技能 开发技术`、`开发技术`、`AI应用开发`。
- [x] 独立题库生成会尽量补满本轮请求数量；如果模型返回不足或重复，会继续补题，最终不足时保留部分结果并提示部分完成。
- [x] 独立题库生成已新增后台 job 和 SSE 进度接口：
  - `POST /api/tasks/{taskId}/question-bank/generation-jobs`
  - `GET /api/tasks/{taskId}/question-bank/generation-stream/{jobId}`
- [x] 独立题库 Markdown 下载接口已新增：
  - `GET /api/tasks/{taskId}/question-bank/markdown-download/{jobId}`
- [x] Markdown 题库快速链路默认一次生成 15 道题和参考答案，通常只进行 1 次模型调用；格式不合格时最多再修复 1 次。
- [x] mock 面试只负责“会话式追问”，不再承担批量题库职责；当前保留即时 mock 接口，批量题库已由独立 service 和接口承担。

### 4. 按简历顺序推进题目

用户想法：面试官拿到简历通常从上往下看，应严格按照简历顺序依次提问。

- [x] 简历解析时保留段落顺序，例如：基本信息、教育、工作经历、项目经历、技能栈、自我评价；当前以段落级 `sections[].order` 写入 `resume_profiles.structured_json`。
- [x] 为经历和项目生成稳定的 `resume_section_order`、`project_order`、`experience_order`；当前通过 `resume_profiles.structured_json.sections[].items[]` 保存条目级顺序，不额外新增数据库列。
- [x] 题库生成时按简历顺序写入 `source_order`，前端默认按该顺序扁平展示；当前由题库生成 prompt 要求 LLM 沿简历顺序生成，服务端按已有最大 `source_order` 递增入库，保证连续追加。
- [x] mock 面试会话中维护当前简历段落和追问轮次；当前由 `answer_records` 历史对话实时推导当前主题和轮次，并写入下一问 prompt。
- [x] mock 面试推进主题已过滤为专业技能、工作/实习经历和项目经历，并按专业技能优先推进，不再从教育、获奖、证书、校园、个人信息或直接从项目经历切入。
- [x] 同一主题追问 1-3 轮后，再进入简历下一个主题。
- [x] 当用户回答过泛时优先追问细节，不直接跳到下一个简历点。
- [x] 增加测试：覆盖解析后保存有序简历大纲和项目/经历条目顺序、mock 提问 prompt 按简历段落顺序传递、泛泛回答继续追问当前主题、3 轮具体回答后进入下一个主题。

### 5. 文本 1v1 模拟面试会话持久化

- [x] 新增 `MockSessionService`，负责创建、查询、结束模拟面试会话；同一任务重复进入时会优先复用最近的 `ACTIVE` 会话，没有活跃会话时恢复最近一次历史会话，避免任务入口直接开新对话。
- [x] 新增 `AnswerRecordService`，负责保存每轮问题、用户回答和 AI 追问；评分和建议字段保留，待 P0 第 6 项写入。
- [x] 新增接口草案：
  - `POST /api/tasks/{taskId}/mock-sessions`
  - `GET /api/mock-sessions/{sessionId}`
  - `POST /api/mock-sessions/{sessionId}/answers`
  - `POST /api/mock-sessions/{sessionId}/end`
- [x] 每次生成下一问时带上已问问题列表，避免重复。
- [x] 每次用户回答后生成追问或进入下一题，并保存完整上下文。
- [x] 前端 `MockInterview.vue` 改为依赖 `sessionId`，刷新页面后可恢复会话。
- [x] 从对话页返回首页时保留 `ACTIVE` 会话；只有点击“结束面试”才结束会话，避免历史任务入口重新进入时误开新会话。
- [x] 当前模型上下文由 `answer_records` 还原为历史对话并显式传入 prompt；Spring AI `ChatMemory` 可作为后续 `SpringAiLlmClient` 内部增强，但本任务不依赖内存态仓库保存页面历史。

### 6. 评分和报告

- [x] 新增固定评分维度：完整度、技术准确性、项目一致性、表达结构、业务理解、深度、JD 匹配度。
- [x] 点击结束面试后统一生成结构化评分 JSON，并回填每轮回答；不在每次回答后实时评分，避免打断模拟面试节奏。
- [x] 评分和报告生成支持模型 JSON 返回不稳定时的服务端兜底，避免结束面试后流程中断。
- [x] 面试结束后生成完整报告：
  - 面试过程完整记录。
  - 每题原始回答。
  - AI 追问。
  - 每轮评分。
  - 关键短板。
  - 可复述的优化回答。
  - 下一步复习建议。
- [x] 新增报告接口：
  - `POST /api/mock-sessions/{sessionId}/report/generate`
  - `GET /api/mock-sessions/{sessionId}/report`
- [x] 前端新增报告页。
- [x] 首页最近任务新增已生成报告入口；任务列表接口返回最近报告摘要，离开报告页后可重新打开报告。

## P1 - 历史记录和复盘能力

### 1. 历史记录后端接口

用户想法：增加历史记录后端接口，记录每次 1v1 语音面试完整记录，并能通过历史记录找到之前的面试记录。

- [ ] 新增历史记录查询接口：
  - `GET /api/mock-sessions`
  - `GET /api/mock-sessions/{sessionId}`
  - `GET /api/tasks/{taskId}/mock-sessions`
- [x] 已先补齐任务级最近记录接口 `GET /api/tasks`，用于主页找回独立题库；完整 mock session 历史仍待实现。
- [ ] 支持按任务、岗位、状态、创建时间筛选。
- [ ] 返回列表摘要：岗位、任务名、开始时间、结束时间、题目数、总时长、总体评分、是否有报告。
- [ ] 详情接口返回完整会话记录、回答记录、评分、报告引用。
- [ ] 前端新增历史记录页和历史详情页。
- [ ] 上传中心的“历史记录”按钮接入真实页面。

### 2. 面试复盘体验

- [ ] 在历史详情页展示逐轮对话时间线。
- [ ] 支持筛选低分回答、追问较多的问题、高风险问题。
- [ ] 支持复制某一题的优化回答。
- [ ] 支持重新开始同一任务的模拟面试。
- [ ] 支持从历史会话生成二次复盘报告。

## P2 - 语音 1v1 模拟面试

用户想法：像真实模拟面试一样接入语音，进行 1v1 问答；回答不好时面试官追问；结束后生成完整记录用于复盘。

### 1. 语音输入输出基础

- [ ] 前端增加语音面试模式入口。
- [ ] 选择语音技术路线：
  - 浏览器 Web Speech API 作为 MVP 快速方案。
  - 或接入第三方 ASR/TTS 服务，效果更稳定但成本和配置更高。
- [ ] 语音输入转文字后仍走统一的 `mock_sessions` / `answer_records` 后端模型。
- [ ] AI 问题和追问支持 TTS 播放。
- [ ] 提供文本兜底：语音识别失败时允许手动编辑回答。

### 2. 语音会话流程

- [ ] 面试官语音播报问题。
- [ ] 用户点击/自动开始录音。
- [ ] 录音结束后转写为文本，用户可确认或修改。
- [ ] 后端根据转写文本生成追问、评分或下一题。
- [ ] 如果回答不完整、泛泛而谈、缺少项目细节或技术机制，AI 优先追问。
- [ ] 支持暂停、继续、结束面试。

### 3. 语音面试记录

- [ ] 保存语音面试的转写文本。
- [ ] 可选保存音频文件元数据和存储路径；如果保存音频，必须在 UI 中明确提示隐私影响。
- [ ] 每轮记录包含：
  - AI 问题文本。
  - AI 问题音频状态。
  - 用户回答转写文本。
  - 转写置信度。
  - AI 追问。
  - 评分和建议。
  - 时间戳和耗时。
- [ ] 报告中标记语音表达问题，例如回答过短、停顿过多、结构混乱；音频流畅度评分可以放到后续增强。

### 4. 隐私和安全

- [ ] 开始语音面试前提示：录音、转写文本、简历材料可能发送给模型或语音服务商。
- [ ] 支持不保存原始音频，仅保存转写文本。
- [ ] 删除历史记录时同步删除关联音频、转写、报告和文件。
- [ ] 日志不得打印完整回答、完整简历、音频路径中的敏感信息。

## P3 - 工程质量和可维护性

- [ ] 整理编码和终端显示问题，确保中文文档、prompt、测试输出在 Windows/PowerShell 下可读。
- [ ] 为前端增加单元测试或组件测试，覆盖上传表单、mock 面试提交、错误状态。
- [ ] 增加后端 service 层测试，覆盖题库生成、答案生成、评分报告、历史记录。
- [ ] 引入统一 traceId，记录 LLM 调用耗时、模型名称、失败原因，但不记录敏感正文。
- [ ] 增加统一错误码，前端按错误码展示可理解提示。
- [ ] 增加模型配置页面和连接测试接口。
- [ ] 增加 API Key 加密存储能力。
- [ ] 增加文件删除和任务删除能力，确保数据库记录和本地文件一致清理。

## 建议实施顺序

1. 先完成 MySQL 持久化和核心表结构。
2. 再抽离题库生成/答案生成功能，形成与模拟面试平级的“独立题库”。
3. 然后实现文本 1v1 mock session 持久化、评分和报告。
4. 接着做历史记录页面和后端查询接口。
5. 最后在稳定的文本会话模型上叠加语音输入输出。

原因：语音面试本质上是输入输出形态升级，核心仍然依赖会话、追问、评分、报告和历史记录。如果先做语音，后面仍然要返工补数据模型。
