# DEV_LOG

## 2026-05-25 - 修复 Markdown 题库格式校验过严

### 背景

实际生成时模型可能会把题目标记写成 `Q1:` / `Question 1:`，或把“参考答案：”写成“答案：”“参考回答：”。旧实现只接受完全匹配的“问题 N：”和“参考答案：”，导致内容可用但被判定为格式不合格，前端提示“模型未返回符合格式的 Markdown 题库，请重试”。

### 本次改动

- 放宽 `QuestionBankMarkdownServiceImpl` 的 Markdown 识别规则，兼容 `问题 N`、`Q N`、`Question N` 以及“参考答案/参考回答/答案/Answer”。
- 生成文件前增加本地规范化兜底：
  - 自动把 `Q1:` / `Question 1:` 规范成 `**问题 1：...**`。
  - 自动把“答案：”“参考回答：”规范成 `**参考答案：**`。
  - 缺少标准标题时补 `# 📋 面试问题与参考答案`。
  - 缺少总结时补 `## 🎯 总结`。
- 如果模型两轮后仍未完全达到 15 道的标准格式，但已有可用 Markdown 内容，会先保存文件并在文件末尾追加“生成质量提示”，避免页面直接失败。
- `QuestionControllerTest` 新增非标准标记回归测试，覆盖模型返回 `Q1:` + `答案：` 时仍能生成可下载 Markdown。

### 验证

```bash
mvn -Dtest=QuestionControllerTest test
```

结果：题库控制器 18 个测试通过。

## 2026-05-25 - 题库生成改为 Markdown 文件下载

### 背景

独立题库页此前会在网站内持续展示“问题 + 参考答案”，并复用小批次追加逻辑：先生成题目，再逐题生成答案。这个流程适合题库入库和页面阅读，但用户当前目标是更轻量的下载型题库：点击一个按钮后生成一份 Markdown 文件，里面包含针对整份简历和项目源码包的 15 个问题与参考答案，页面只显示生成中的圆圈加载和完成后的下载入口。

性能上，旧链路生成 15 道题通常会变成“多轮题目生成 + 逐题答案生成”，模型调用次数偏多。新需求优先追求速度，因此本次改为一次性生成完整 Markdown，格式不合格时最多再修复一次。

### 本次改动

- 新增 `QuestionBankMarkdownService` 和 `QuestionBankMarkdownServiceImpl`：
  - 基于解析后的简历聚焦内容、源码摘要和可选 JD 拼装压缩上下文。
  - 单次调用 `LlmClient.generate` 直接生成完整 Markdown 题库，默认 15 道题和参考答案。
  - 对 Markdown 做轻量校验：必须包含“面试问题与参考答案”、足够数量的“问题 N：”、足够数量的“参考答案：”以及总结。
  - 首次格式不合格时最多再发起 1 次修复调用。
  - 生成结果保存到 `storage/generated/{taskId}/interview-question-bank-*.md`。
- 新增 Prompt 模板 `question-bank-markdown-system.md`，约束输出格式接近用户截图：
  - `# 📋 面试问题与参考答案`
  - 按技术主题分组。
  - 每题使用 `**问题 N：...**` 和 `**参考答案：**`。
  - 题目之间使用 `---`。
  - 最后输出 `## 🎯 总结`。
- 调整题库后台 job：
  - `POST /api/tasks/{taskId}/question-bank/generation-jobs` 现在启动 Markdown 题库生成任务。
  - `GET /api/tasks/{taskId}/question-bank/generation-stream/{jobId}` 返回阶段、进度、下载 URL 和文件名。
  - 新增 `GET /api/tasks/{taskId}/question-bank/markdown-download/{jobId}` 下载生成的 Markdown 文件。
- `QuestionBank.vue` 改为文件生成/下载页面：
  - 不再在网站内展示题目和答案正文。
  - 点击“生成题库文件”后显示圆圈 loading 和进度文案。
  - 生成完成后只显示“下载 Markdown”。
  - 仍保留“解析结果”和“模拟面试”入口。
- `frontend/src/api/question.ts` 和 `frontend/src/types/question.ts` 增加 Markdown 下载链接所需字段和 URL 拼装。
- `QuestionControllerTest` 新增回归测试，验证 Markdown 题库可以通过一次 LLM 调用生成、保存为 `.md` 文件，并包含标题、问题 15、参考答案和总结。

### 验证

```bash
mvn -Dtest=QuestionControllerTest test
mvn test
npm.cmd run build
```

结果：题库控制器 17 个测试通过；后端完整测试 50 个通过；前端构建通过。前端构建仍有既有的 `@vueuse/core` Rolldown pure annotation 警告和 chunk size 警告，未影响产物生成。

## 2026-05-25 - 优化题库出题质量和关注范围

### 背景

当前独立题库已经支持按简历顺序追加生成题目和参考答案，但题库生成上下文仍会把完整简历文本和完整简历大纲传给模型。这样模型虽然被 prompt 要求优先围绕项目和技能出题，但仍可能被教育经历、获奖经历、证书、校园经历、自我评价等低相关内容干扰，导致题目偏离“专业技能、项目相关经历和主要工作”的准备目标。

补充反馈中发现，过滤低相关内容后仍存在两个体验问题：如果简历中项目经历排在专业技能前，模型容易直接从项目开始面试；参考答案也容易输出为一整段长文本，不像真实面试问答中按短段落表达。

继续使用真实 PDF 简历截图排查后，又发现三个体验问题：

- `专业技能` 标题在 PDF 解析后可能不是单独一行，例如会变成“专业技能 开发技术”，导致原来的精确标题识别漏掉技能区。
- 用户点击“继续生成 3 道”时，模型如果只返回 1 道题或返回重复题，服务端会保留这 1 道并结束，用户看到的结果和按钮预期不一致。
- 独立题库生成仍是同步串行请求，需要等题目和所有答案都生成完才返回，长时间只有“生成中”状态。

### 本次改动

- 新增 `ResumeQuestionFocusExtractor`，专门为题库生成、答案生成和文本模拟面试提问/参考回答提取聚焦简历上下文：
  - 保留专业技能、技术栈、工作/实习经历、项目经历、主要工作职责等内容。
  - 排除基本信息、教育经历、获奖经历、奖学金、证书、校园经历、自我评价等低相关内容。
  - 对未归类内容仅在明显包含项目、技术栈、职责、实现、优化、AI/RAG/Agent 等关键词时才纳入。
- `QuestionGenerationServiceImpl` 改为使用聚焦简历上下文，并且“简历顺序大纲”也使用同一份过滤后的内容，避免教育和获奖内容通过大纲重新进入 LLM prompt。
- `AnswerGenerationServiceImpl` 改为使用聚焦简历上下文生成参考答案，避免答案引用教育、获奖、证书或个人信息。
- `MockInterviewServiceImpl` 的下一问和 answer draft 也改为使用聚焦简历上下文，避免 1v1 模拟面试从教育、获奖、证书、校园或个人信息切入。
- `ResumeInterviewProgressPlanner` 只把技能、工作/实习经历和项目经历纳入模拟面试推进主题，跳过教育、获奖、证书等低相关段落。
- `ResumeOutlineExtractor` 增加获奖、证书、校园经历等标题识别，避免这些段落混入前一个可出题段落。
- 收紧 `question-generate-system.md`：
  - 明确只围绕专业技能、技术栈、工作/实习经历、项目经历、主要职责、源码摘要和 JD 技能/职责匹配点出题。
  - 明确禁止围绕教育、学校、GPA、获奖、证书、校园、个人信息等内容出题。
- 收紧 `answer-generate-system.md`：
  - 明确回答依据只来自技能、项目、工作职责、源码摘要和 JD 匹配点。
  - 偏泛题目也要主动落回项目模块、主要职责或技术实现。
- 收紧 `mock-interview-question-system.md` 和 `mock-interview-answer-system.md`，让文本 1v1 模拟面试遵循同样的关注范围。
- `QuestionControllerTest` 和 `MockInterviewControllerTest` 新增回归测试，验证题库、参考答案、mock 提问和 answer draft 传给 LLM 的 user prompt 会保留技能/工作/项目内容，并排除具体学校和获奖信息。
- `ResumeQuestionFocusExtractor` 的输出顺序调整为专业技能优先，其后是工作/实习经历、项目经历和少量可用未归类技术内容，避免模型忽略专业技能板块。
- `ResumeInterviewProgressPlanner` 的 mock 面试主题推进也改为专业技能优先，开场或新主题优先从技术栈使用场景切入，再落到项目和工作职责。
- `question-generate-system.md` 新增真实面试式问题链约束：技能使用场景 -> 项目/工作解决的问题 -> 最难点 -> 设计原因 -> 具体实现 -> 风险、边界或优化。
- `answer-generate-system.md` 和 `mock-interview-answer-system.md` 要求参考答案拆成 2 到 4 个短段落，段落之间用空行或 `\n\n` 分隔，避免输出一整段长答案。
- `QuestionBank.vue` 按空行拆分 `directAnswer`，在独立题库页以多个短段落展示参考答案。
- 回归测试补充验证专业技能在 prompt 中排在工作/项目之前，并验证题库和 mock answer prompt 都包含短段落答案要求。
- `ResumeQuestionFocusExtractor` 增强标题识别：
  - 支持 `专业技能 开发技术` 这类 PDF 解析后的组合标题。
  - 支持 `开发技术`、`AI应用开发`、`AI 开发` 等技能区小标题。
  - 收紧容易误伤正文的别名，避免把工作经历中的“后端开发”误判为技能标题。
- `QuestionBankServiceImpl` 改为按本轮目标数量补题：
  - 请求生成 3 道时，如果模型第一轮只返回 1 道，会继续请求剩余 2 道。
  - 每轮带上已有题目，继续复用标题+正文指纹去重。
  - 如果补题阶段失败但前面已有可用题，会保留部分结果并通过进度事件说明“部分完成”，不再直接丢掉已生成内容。
- 新增题库生成任务级 SSE：
  - `POST /api/tasks/{taskId}/question-bank/generation-jobs` 创建后台生成任务。
  - `GET /api/tasks/{taskId}/question-bank/generation-stream/{jobId}` 通过 `SseEmitter` 推送生成进度。
  - 事件包含状态、阶段、进度、提示文案和当前题库快照。
- `QuestionBank.vue` 改为使用后台 job + EventSource：
  - 生成过程中显示真实阶段和进度条。
  - 已保存题目和答案会随 SSE 事件逐步出现在页面上。
  - SSE 失败时提示连接中断，并保留已保存结果。

### 验证

```bash
mvn -Dtest=QuestionControllerTest test
mvn test
npm.cmd run build
```

结果：题库控制器 16 个测试通过；mock 面试控制器 15 个测试通过；后端完整测试 49 个通过；前端构建通过。直接执行 `npm run build` 会被当前 PowerShell 执行策略拦截 `npm.ps1`，已改用 `npm.cmd run build` 验证。前端构建仍有既有的 `@vueuse/core` Rolldown pure annotation 警告和 chunk size 警告，未影响产物生成。

## 2026-05-24 - 完成按简历顺序推进题目

### 背景

TODO 中 P0 的“按简历顺序推进题目”此前已完成段落级简历大纲、题库 `source_order` 和 mock prompt 的顺序提示，但还缺少项目/经历条目级顺序，以及文本 mock 会话中“当前简历主题”和“追问轮次”的显式维护。结果是模型虽然能看到简历顺序，但服务端没有给出明确的当前推进状态，遇到泛泛回答时也缺少强约束。

### 本次改动

- 增强 `ResumeOutlineExtractor`：在原有 `sections[]` 基础上，为工作经历和项目经历提取有序 `items[]`。
- 条目级顺序字段包括：
  - `resumeSectionOrder`
  - `experienceOrder`
  - `projectOrder`
  - `itemType`
  - `title`
  - `contentPreview`
- 新增 `ResumeInterviewProgressPlanner`，基于简历大纲和历史对话推导当前 mock 面试推进状态：
  - 当前简历主题。
  - 当前主题追问轮次。
  - 当前主题对应的项目/经历顺序。
  - 上一轮回答是否偏泛。
  - 下一问应继续追问还是进入下一个主题。
- `MockInterviewServiceImpl` 的下一问 user prompt 新增“简历推进状态”，让模型明确遵守当前主题和追问轮次。
- 收紧 `mock-interview-question-system.md`，要求模型必须遵守“简历推进状态”。
- 本次没有新增数据库字段，条目级顺序继续保存在 `resume_profiles.structured_json`，mock 推进状态由 `answer_records` 历史对话实时推导。

### 验证

```bash
mvn -Dtest=PersistenceIntegrationTest#parseResultIsStoredAndLoadedFromDatabase test
mvn "-Dtest=MockInterviewControllerTest#persistentSessionPromptTracksResumeTopicAndFollowUpRoundForVagueAnswers,MockInterviewControllerTest#questionUserPromptMovesToNextResumeTopicAfterThreeConcreteAnswers" test
```

结果：简历条目级顺序持久化测试通过；mock 会话当前主题/追问轮次测试通过。Windows/PowerShell 下 Maven 日志仍有既有中文乱码显示问题，测试本身通过。

## 2026-05-24 - 完成结束后统一评分和面试报告

### 背景

TODO 中 P0 的“评分和报告”要求补齐文本 1v1 模拟面试的最后闭环。此前 `mock_sessions` / `answer_records` 已经能持久化会话、问题、用户回答和 AI 追问，但评分字段保留为空，`interview_reports` 表也尚未有真实业务写入。根据本次确认，评分和报告不在每轮回答后生成，而是在用户点击“结束面试”后统一生成。

### 本次改动

- 新增固定评分维度：完整度、技术准确性、项目一致性、表达结构、业务理解、深度、JD 匹配度。
- 新增 `ScoringService`，在面试结束后批量读取本场 `answer_records`，调用独立 prompt `interview-score-system.md` 生成结构化评分 JSON。
- 新增 `ReportService`，负责：
  - 校验会话必须已结束。
  - 统一生成整场评分。
  - 将每轮 `score_total`、`score_json`、`improvement_advice`、`better_answer` 回填到 `answer_records`。
  - 调用独立 prompt `report-generate-system.md` 生成复盘报告正文。
  - 将总体评分、维度评分、高风险问题、短板总结、复习计划和 Markdown 报告写入 `interview_reports`。
- 新增报告接口：
  - `POST /api/mock-sessions/{sessionId}/report/generate`
  - `GET /api/mock-sessions/{sessionId}/report`
- 前端新增 `Report.vue` 报告页，展示总体评分、7 个能力维度、高风险问题、低分回答复盘、可复述优化回答和完整 Markdown 报告。
- `MockInterview.vue` 的“结束面试”流程改为：先结束会话，再统一生成报告，成功后跳转报告页。
- 保持每轮提交回答接口职责不变：提交回答时仍只保存回答并生成下一问/追问，不实时评分。

### 验证

```bash
mvn -Dtest=ReportControllerTest test
mvn test
npm run build
```

结果：报告控制器 2 个测试通过；后端完整测试 41 个通过；前端构建通过。前端构建仍有既有的 `@vueuse/core` Rolldown pure annotation 警告和 chunk size 警告，未影响产物生成。

### 补充修复

- 修复真实模型返回非标准评分 JSON 时报告生成失败的问题；评分 JSON 两次解析或校验失败后，服务端会生成保守兜底评分，继续回填 `answer_records` 并生成面试报告。
- 报告正文 JSON 两次解析失败时，也会生成兜底 Markdown 报告，避免用户点击“结束面试”后流程中断。
- 启动中的本地 8080 后端需要重启后才能加载新增报告接口和兜底逻辑；本次已重启本地后端服务。

补充验证：

```bash
mvn -Dtest=ReportControllerTest test
mvn test
npm run build
```

结果：报告控制器 3 个测试通过；后端完整测试 42 个通过；前端构建通过。前端构建仍有既有的 `@vueuse/core` Rolldown pure annotation 警告和 chunk size 警告，未影响产物生成。

### 补充找回入口

- 修复离开报告页后无法从首页找回已生成报告的问题。
- `GET /api/tasks` 和 `GET /api/tasks/{taskId}` 的任务响应新增最近报告摘要：`latestReportId`、`latestReportSessionId`、`latestReportScore`、`latestReportCreatedAt`。
- 首页“最近的面试准备”在任务已有报告时显示“报告”按钮，点击后直接进入既有报告页，不新增历史记录页面，也不改变报告生成流程。

补充验证：

```bash
mvn -Dtest=PersistenceIntegrationTest#listsRecentTasksForHomeEntry test
npm run build
```

结果：最近任务接口回归测试通过；前端构建通过。前端构建仍有既有的 `@vueuse/core` Rolldown pure annotation 警告和 chunk size 警告，未影响产物生成。

## 2026-05-24 - 完成文本 1v1 模拟面试会话持久化

### 背景

TODO 中 P0 的“文本 1v1 模拟面试会话持久化”要求把当前前端内存态的即时 mock 面试改造为后端持久化会话。此前 `MockInterview.vue` 只把对话保存在页面状态中，刷新后会丢失；后端已有 `mock_sessions` 和 `answer_records` 表、Entity、Mapper，但没有真实业务写入。

### 本次改动

- 新增 `MockSessionService`，负责创建、查询、提交回答和结束模拟面试会话。
- 新增 `AnswerRecordService`，负责保存会话中的面试官问题、用户回答和 AI 下一问/追问；评分和建议字段本次保留为空，留给后续“评分和报告”任务写入。
- 新增持久化会话接口：
  - `POST /api/tasks/{taskId}/mock-sessions`
  - `GET /api/mock-sessions/{sessionId}`
  - `POST /api/mock-sessions/{sessionId}/answers`
  - `POST /api/mock-sessions/{sessionId}/end`
- `MockInterviewServiceImpl` 生成下一问时增加“已问问题列表”上下文，要求模型避免重复已问问题；如果继续同一主题，需要基于用户上一轮回答追问更具体细节。
- 前端 `MockInterview.vue` 改为优先依赖 `sessionId`：
  - 没有 `sessionId` 时创建后端会话，并把 `sessionId` 写回路由 query。
  - 有 `sessionId` 时调用详情接口恢复历史消息。
  - 提交回答时调用 session answer 接口，刷新页面后可恢复会话。
  - 结束面试时调用后端结束接口。
- 保留旧即时 mock 接口 `/api/tasks/{taskId}/mock-interview/messages` 和 `/api/tasks/{taskId}/mock-interview/answer-draft`，避免破坏已有调用和测试。

### 验证

```bash
mvn -Dtest=MockInterviewControllerTest test
mvn test
npm run build
```

结果：mock 面试控制器 10 个测试通过；后端完整测试 37 个通过；前端构建通过。前端构建仍有既有的 `@vueuse/core` Rolldown pure annotation 警告和 chunk size 警告，未影响产物生成。

### 补充修复

- 修复从任务入口再次进入模拟面试时总是创建崭新会话的问题。
- `POST /api/tasks/{taskId}/mock-sessions` 现在会优先返回该任务最近的 `ACTIVE` 会话；只有没有活跃会话时才生成新的开场问题并创建新会话。
- 增加回归测试覆盖同一任务重复进入模拟面试时复用原 session、保留历史消息且不额外调用 LLM 生成新开场题。
- 修复对话页左上“返回首页”误调用结束会话接口的问题；现在返回首页会保留 `ACTIVE` 会话，只有显式点击“结束面试”才会把会话标记为 `COMPLETED`。
- 为兼容此前被误结束的会话，任务入口在找不到 `ACTIVE` 会话时会恢复该任务最近一次会话并重新置为 `ACTIVE`，避免首页“模拟面试”入口直接开新对话。
- 复查 Spring AI ChatMemory 文档后，本次没有引入框架内存仓库；当前项目已通过业务表 `mock_sessions` / `answer_records` 持久化，并在每次模型调用时把历史对话和已问问题列表显式传入 prompt。后续如果改造 `SpringAiLlmClient`，可按 Spring AI 文档使用 `MessageChatMemoryAdvisor` 并通过 `ChatMemory.CONVERSATION_ID` 传入 `sessionId`。

验证：

```bash
mvn -Dtest=MockInterviewControllerTest test
```

结果：mock 面试控制器 12 个测试通过。

## 2026-05-24 - 主页增加最近任务和题库找回入口

### 背景

用户在生成独立题库后，如果误退回主页，就无法重新找到刚才生成的题库。原因是主页“历史记录”按钮没有接入真实数据，后端也没有任务列表接口，只能通过已知 `taskId` 进入题库。

### 本次改动

- `InterviewTaskService` 增加 `listRecentTasks`，数据库实现按 `updated_at` 和 `created_at` 倒序返回最近任务。
- `InterviewTaskController` 新增 `GET /api/tasks?limit=10`，用于主页读取最近任务。
- 前端 `api/task.ts` 增加 `listTasks`。
- `UploadCenter.vue` 在主页展示“最近的面试准备”，每条任务提供：
  - 题库入口。
  - 解析结果入口。
  - 模拟面试入口。
- 顶部“历史记录”按钮会刷新最近任务并滚动到历史任务区域。
- 增加回归测试覆盖主页历史入口所需的最近任务接口。

### 验证

```bash
mvn -Dtest=PersistenceIntegrationTest#listsRecentTasksForHomeEntry test
mvn test
npm run build
```

结果：新增定向测试通过；后端完整测试 33 个通过；前端构建通过。前端构建仍有既有的 `@vueuse/core` Rolldown pure annotation 警告和 chunk size 警告，未影响产物生成。

## 2026-05-24 - 独立题库改为按简历顺序扁平展示

### 背景

独立题库页仍按 Java、Spring、数据库等模块展示，并显示题目总数、已生成答案等统计卡片。用户期望它更像一份按简历顺序整理的面试问答清单：只展示“问题 N”和“参考答案”，每次追加生成后序号自然递增。另外，部分答案中出现了 `[内容已截断]`，影响直接复习使用。

### 本次改动

- `QuestionBankServiceImpl` 不再按技术模块分组，改为返回单个按 `source_order` 排序的题库列表。
- `question-generate-system.md` 强化约束：题目必须严格按简历从上到下推进，追加生成时从已有题目之后继续，不按技术模块重新分组。
- `QuestionBank.vue` 移除顶部统计卡片，只保留生成状态和连续问答列表。
- 独立题库页不再展示模块标题，只展示 `问题 1`、`问题 2`、`问题 3` 等连续序号和参考答案。
- `AnswerGenerationServiceImpl` 保存用户可见答案时不再使用带 `[内容已截断]` 标记的截断函数。
- `ReferenceAnswerTextSanitizer` 会清理历史答案中已经存在的 `[内容已截断]` 标记。
- 增加回归测试覆盖历史截断标记清理。

### 验证

```bash
mvn -Dtest=QuestionControllerTest test
mvn test
npm run build
```

结果：题库控制器 12 个测试通过；后端完整测试 32 个通过；前端构建通过。前端构建仍有既有的 `@vueuse/core` Rolldown pure annotation 警告和 chunk size 警告，未影响产物生成。

## 2026-05-24 - 清理独立题库答案 JSON 外壳并收敛口述答案

### 背景

独立题库页出现了参考答案直接展示模型结构化 JSON 的问题，例如把 `answerType`、`directAnswer` 等字段原样显示给用户。同时答案内容偏长、偏复习资料化，不适合直接在面试中口述。

### 本次改动

- `AnswerGenerationServiceImpl` 支持解析“JSON 字符串里包 JSON 对象”的模型返回，避免把整段结构化 JSON 当成普通文本兜底保存。
- 新增 `ReferenceAnswerTextSanitizer`，在保存和响应时清理历史脏数据中的 JSON 外壳，只保留对应答案字段文本。
- `ReferenceAnswerResponse` 返回前会清洗答案字段，已经入库的旧脏答案刷新后不再直接暴露 `answerType`、`directAnswer` 等结构字段。
- 独立题库页继续只展示 `directAnswer`，不展示详细理解、项目关联和坑点，页面形态更接近“问题 + 可直接口述的参考答案”。
- 收紧 `answer-generate-system.md`，要求使用第一人称、口语化、只回答当前问题，`directAnswer` 控制在 120-220 字。
- 增加回归测试覆盖：
  - 模型返回外层 JSON string 时能正确拆出答案。
  - 数据库已存在 JSON 外壳答案时，题库列表接口会返回清洗后的口述答案。

### 验证

```bash
mvn -Dtest=QuestionControllerTest test
mvn test
npm run build
```

结果：题库控制器 11 个测试通过；后端完整测试 31 个通过；前端构建通过。前端构建仍有既有的 `@vueuse/core` Rolldown pure annotation 警告和 chunk size 警告，未影响产物生成。

## 2026-05-24 - 参考答案非 JSON 时保留普通文本兜底

### 背景

独立题库生成中，参考答案阶段即使经过一次 JSON 修复，模型仍可能继续返回普通文本而不是 JSON。此前这种情况会返回 `模型未返回可解析的参考答案 JSON，请重试`，导致整批题库生成失败。

### 本次改动

- `AnswerGenerationServiceImpl` 在两次 JSON 解析均失败后，不再直接中断题库生成。
- 如果模型返回了普通文本，会将普通文本包装成 `MIXED` 类型参考答案并入库。
- 如果模型没有返回可用文本，则基于题目标题生成一个保守兜底答案，保证独立题库接口不因单题答案格式失败而整体失败。
- 兜底答案会在 `caveats` 中标记“模型未返回标准 JSON，系统已保留可用文本作为参考答案”，便于后续人工复核。
- 增加回归测试覆盖“两次参考答案均非 JSON，但仍成功保存普通文本答案”的场景。

### 验证

```bash
mvn -Dtest=QuestionControllerTest test
mvn test
```

结果：题库控制器 9 个测试通过；后端完整测试 29 个通过。

## 2026-05-24 - 修复独立题库参考答案非 JSON 失败

### 背景

独立题库生成会同步生成参考答案。此前题目生成已有 JSON 修复逻辑，但参考答案生成只做了一次 JSON Mode 调用；当模型返回解释性文本或非 JSON 内容时，接口仍会返回 `Generated content does not contain JSON`。

### 本次改动

- `AnswerGenerationServiceImpl` 增加参考答案 JSON 修复逻辑。
- 首次参考答案输出不可解析时，会带上上一轮输出和原始任务，再次要求模型只返回合法 JSON。
- 第二次仍失败时，返回更明确的错误：`模型未返回可解析的参考答案 JSON，请重试`。
- 增加回归测试：独立题库生成中题目成功、答案第一次非 JSON、修复后成功。

### 验证

```bash
mvn -Dtest=QuestionControllerTest test
mvn test
npm run build
```

结果：题库控制器 8 个测试通过；后端完整测试 28 个通过；前端构建通过。

## 2026-05-24 - 增强独立题库生成中的状态反馈

### 背景

独立题库生成是同步请求，后端会先生成题目，再为新题同步生成参考答案。真实模型调用可能需要几十秒到数分钟，原页面只有按钮文案变为“生成中...”，用户难以判断请求是否已经发出、是否仍在生成。

### 本次改动

- `QuestionBank.vue` 增加全宽生成状态区，点击生成后立即显示“正在生成独立题库”。
- 状态文案明确说明正在生成题目并同步生成参考答案，通常需要 30 秒到 2 分钟。
- 请求超过 20 秒后，状态文案自动切换为“模型仍在生成中，请不要刷新页面”。
- 生成期间禁用“生成独立题库/继续生成”和“模拟面试”按钮，避免重复请求或中途跳转。
- 请求结束、失败或页面卸载时清理计时器，避免状态残留。

### 验证

```bash
npm run build
```

结果：前端构建通过；仍有既有的 `@vueuse/core` Rolldown pure annotation 警告和 chunk size 警告。

## 2026-05-24 - 修正独立题库为平级复习功能

### 背景

此前题库页面被实现为“模拟面试前的准备工作台”，与用户期望不一致。用户需要的是和“模拟面试”平级的独立题库功能：生成一份按模块组织的复习资料，题目和参考答案同步生成，形态接近“问题 + 参考答案”的文档。

### 本次改动

- 新增 `QuestionBankService`，聚合题目生成和答案生成：每次生成新题后，会同步为新题生成参考答案。
- 新增独立题库聚合接口：
  - `POST /api/tasks/{taskId}/question-bank/generate`
  - `GET /api/tasks/{taskId}/question-bank`
- 新增题库分组响应 DTO：`QuestionBankGroupResponse` 和 `QuestionBankItemResponse`，按 Java 基础、Spring/微服务、数据库/缓存、项目源码、AI/Agent、行为面试等模块返回。
- 新增 `QuestionBank.vue`，以阅读型文档展示“模块 -> 问题 -> 参考答案”，替代原准备工作台入口。
- `ParseProgress.vue` 完成后展示两个平级入口：“生成独立题库”和“进入模拟面试”。
- `/workspace` 路由保留为兼容重定向到 `/question-bank`，避免旧链接失效。
- `AnswerGenerationServiceImpl` 的结构化答案生成切换为 `generateJson`，和题库生成一样走 DeepSeek/OpenAI-compatible JSON Mode。

### 验证

```bash
mvn -Dtest=QuestionControllerTest test
```

结果：题库控制器 7 个测试通过，新增覆盖独立题库接口同步生成题目和答案、按模块返回。

## 2026-05-24 - 题库生成改为小批次追加和 DeepSeek JSON Mode

### 背景

题库生成虽然已有非 JSON 输出重试，但在 DeepSeek `deepseek-v4-pro` 场景下仍可能连续返回无法解析的内容。一次生成题目过多会放大 JSON 输出长度、截断和格式漂移风险；用户接受“每次生成少量题目，后续继续生成”的交互方式。

### 本次改动

- `LlmClient` 新增 `generateJson`，Spring AI OpenAI-compatible 调用会携带 `response_format: {"type":"json_object"}`，并将结构化生成温度降为 `0.2`。
- 题库生成默认从 8 道改为每批 3 道，接口入参 `count` 调整为 1-5。
- 生成 prompt 增加“已有题库”上下文，要求模型沿简历顺序继续生成新题，避免重复已有题目。
- 服务端不再信任模型输出的 `sourceOrder` 作为最终顺序，而是按当前任务已有最大 `source_order` 递增入库，保证追加题目排在已有题目后面。
- 服务端会对已有题目和本轮新题做标题+正文指纹去重；如果本轮全部重复，会返回明确错误。
- 如果 3 道小批次生成和 JSON 修复仍失败，后端会自动降级尝试只生成 1 道题。
- 独立题库页按钮改为“生成独立题库 / 继续生成 3 道”，不再表达为重新生成。

### 验证

```bash
mvn -Dtest=QuestionControllerTest test
```

结果：题库控制器 6 个测试通过，覆盖结构化生成、追加生成、已有题目上下文、JSON 修复和失败返回。

## 2026-05-24 - 修复题库生成时模型未返回 JSON 的失败

### 背景

点击工作台“生成题库”时，后端返回 `Generated content does not contain JSON`。原因是题库生成接口要求模型输出可解析 JSON，但实际模型有概率返回解释性文本或非 JSON 内容，导致服务端第一轮解析失败后直接返回 400。

### 本次改动

- `QuestionGenerationServiceImpl` 在首次输出不含可解析 JSON 时，会带上上一轮无效输出和原始任务，使用同一个题库生成 system prompt 重新请求一次。
- 第二轮 prompt 明确要求只输出 JSON 对象，根对象必须包含 `questions` 数组，不允许 Markdown、代码块或解释。
- 如果第二轮仍不可解析，返回更明确的错误：`模型未返回可解析的题库 JSON，请重试或减少生成数量`。
- 补充回归测试覆盖“第一次非 JSON、第二次成功”和“两次均无效后返回 400”的场景。

### 验证

```bash
mvn -Dtest=QuestionControllerTest test
```

结果：题库控制器 5 个测试通过。

已重启本地后端服务，当前 `8080` 端口运行的是包含该修复的进程。

## 2026-05-24 - 完成独立题库和参考答案生成

### 背景

TODO 中 P0 的“独立题库和答案生成功能”要求把当前即时 mock 面试中的提问/参考回答能力抽离成独立题库模块。此前系统只有 `POST /api/tasks/{taskId}/mock-interview/messages` 和 `POST /api/tasks/{taskId}/mock-interview/answer-draft`，适合会话式追问，但没有结构化题库表的真实写入，也没有工作台和题目详情页。

### 本次改动

- 新增 `QuestionGenerationService`，基于解析后的简历、JD、源码摘要和简历顺序大纲调用 LLM，解析结构化 JSON 后写入 `interview_questions`。
- 新增 `AnswerGenerationService`，基于单道题目和候选人材料生成结构化参考答案，并写入或更新 `reference_answers`。
- 新增独立 Prompt 模板：
  - `question-generate-system.md`
  - `answer-generate-system.md`
- 新增题库接口：
  - `POST /api/tasks/{taskId}/questions/generate`
  - `GET /api/tasks/{taskId}/questions`
  - `GET /api/questions/{questionId}`
  - `POST /api/questions/{questionId}/answer/generate`
- 新增题库/答案 DTO 和 LLM 结构化输出 DTO，服务端会校验必填字段，并在 JSON 解析失败时返回可理解错误。
- 前端补齐 `api/question.ts` 和 `types/question.ts`。
- 新增 `Workspace.vue` 作为面试准备工作台，支持生成题库、查看题目统计、筛选和按简历顺序浏览题目。
- 新增 `QuestionDetail.vue`，支持查看题目正文、考察点、追问方向，并生成/重新生成参考答案。
- `ParseProgress.vue` 的完成入口改为进入准备工作台；mock 面试入口保留，但本次不改造 mock session。

### 验证

- 运行新增题库控制器测试：

```bash
mvn -Dtest=QuestionControllerTest test
```

结果：4 个测试通过，覆盖题库生成落库、列表按 `source_order` 返回、答案生成落库、详情携带答案，以及无效结构化输出错误。

- 运行完整后端测试：

```bash
mvn test
```

结果：后端测试 24 个通过，0 失败，0 错误。

- 运行前端构建：

```bash
npm run build
```

结果：构建通过；仍有既有的 `@vueuse/core` Rolldown pure annotation 警告和 chunk size 警告，未影响产物生成。

### 后续注意

- 本次题库生成是同步接口，适合先完成 MVP 工作台闭环；如果后续题量增大或模型耗时明显，应接入已有 `TaskProgressService` 或 SSE 进度机制。
- mock 面试仍是即时会话式调用，尚未改为基于题库或后端 `mock_sessions` 状态推进；这属于 TODO 的 mock session 持久化任务。
- 题目顺序当前使用 LLM 输出的 `sourceOrder`，并以生成顺序兜底；更细的项目/经历条目级顺序仍可在后续解析结构化增强时完善。

## 2026-05-24 - 完成材料异步解析和任务进度

### 背景

TODO 中 P0 的“材料解析和任务状态”要求把现有同步解析改造成可观察的长任务，并补齐 JD 文本进入后端材料体系的问题。此前 `POST /api/tasks/{taskId}/parse` 会阻塞到解析完成后直接返回解析结果，前端上传后也直接等待解析完成再进入 mock 面试页；`UploadCenter.vue` 虽然有 JD 文本框，但没有提交给后端。

### 本次改动

- 将 `POST /api/tasks/{taskId}/parse` 改为启动后台解析任务，立即返回 `TaskProgressResponse`。
- 新增 `GET /api/tasks/{taskId}/parse-progress`，用于前端轮询解析状态、阶段、进度和错误信息。
- 新增 `TaskProgressService`，优先通过 Redis 保存短期任务进度，并在 Redis 不可用时回退到本地内存快照；MySQL 继续保存任务最终状态和进度。
- 新增 `MaterialParseWorker` 承载后台解析流程，按阶段更新进度：开始解析、简历解析、源码摘要、JD 解析、完成或失败。
- 新增 `POST /api/tasks/{taskId}/materials/jd-text`，将前端粘贴的 JD 文本保存为 `JD` 类型材料，并在解析时写入 `jd_profiles`。
- `TaskParseResultResponse` 增加 `jd` 字段，解析结果中可返回 JD 原文和摘要；mock 面试 prompt 的候选人材料上下文会包含 JD。
- 前端上传流程改为提交 JD 文本后启动异步解析，并跳转到新增 `ParseProgress.vue`。
- 新增解析进度/预览页，支持查看任务进度、上传材料、简历文本、源码摘要、JD 摘要和风险提示；解析失败时提供重试入口。

### 验证

- 先新增并运行红灯测试，确认当前实现缺少异步进度和 JD 文本接口：

```bash
mvn "-Dtest=MaterialParseControllerTest#startsParseAsAsyncTaskAndExposesProgress,MaterialParseControllerTest#acceptsJdTextAndIncludesItInParseResult" test
```

结果：2 个测试失败，失败点分别是 `/parse` 没有返回 `data.status`，以及 `/materials/jd-text` 不存在。

- 完成后运行定向测试：

```bash
mvn "-Dtest=MaterialParseControllerTest#startsParseAsAsyncTaskAndExposesProgress,MaterialParseControllerTest#acceptsJdTextAndIncludesItInParseResult" test
```

结果：2 个测试通过。

- 运行完整后端测试：

```bash
mvn test
```

结果：后端测试 20 个通过，0 失败，0 错误。

- 运行前端构建：

```bash
npm run build
```

结果：构建通过；仍有依赖包 `@vueuse/core` 的 Rolldown pure annotation 警告和 chunk size 警告，未影响产物生成。

### 后续注意

- 本次采用 REST 轮询进度接口，没有实现 SSE。SSE 可在后续流式答案/报告生成时统一设计。
- Redis 进度写入在本地测试环境没有 Redis 时会回退到进程内快照；生产环境仍应部署 Redis，以满足短期任务状态跨请求保存。
- JD 解析当前是文本抽取和摘要截断，没有做 LLM 结构化岗位能力抽取；后续题库生成时可基于 `jd_profiles.structured_json` 继续增强。

## 2026-05-24 - 按简历顺序推进模拟提问

### 背景

TODO 中 P0 的“按简历顺序推进题目”要求模拟面试更接近真实面试官阅读简历的方式：先从简历靠前的段落、经历或项目开始，围绕同一主题追问，再进入后续内容。此前系统 prompt 已有顺序约束，但传给 LLM 的上下文主要是整段简历原文，缺少明确的段落顺序结构。

### 本次改动

- 新增 `ResumeOutlineExtractor`，按常见中英文简历标题提取段落级顺序大纲，覆盖基本信息、教育经历、工作经历、项目经历、技能栈、自我评价和未归类内容。
- `MaterialParseServiceImpl` 在保存 `resume_profiles` 时，将段落级顺序大纲写入 `structured_json`，每个段落包含 `order`、`sectionType`、`title` 和 `contentPreview`。
- `MockInterviewServiceImpl` 生成下一问时，在 user prompt 中增加“简历顺序大纲”，让模型在即时 mock 面试中显式看到简历自上而下的结构。
- 增加回归测试：
  - 解析后 `resume_profiles.structured_json` 必须保存有序 `sections`。
  - mock 提问传给 LLM 的 user prompt 必须包含“简历顺序大纲”，并保持教育、工作、项目、技能等段落顺序。

### 验证

- 先运行新增测试，确认修复前失败：
  - `PersistenceIntegrationTest#parseResultIsStoredAndLoadedFromDatabase` 失败点是 `structured_json` 中没有 `sections`。
  - `MockInterviewControllerTest#questionUserPromptIncludesResumeOutlineInResumeOrder` 失败点是 user prompt 中没有“简历顺序大纲”。
- 实现后运行定向测试：

```bash
mvn -Dtest=PersistenceIntegrationTest#parseResultIsStoredAndLoadedFromDatabase test
mvn -Dtest=MockInterviewControllerTest#questionUserPromptIncludesResumeOutlineInResumeOrder test
```

结果：两个定向测试均通过。

### 后续注意

- 当前实现是段落级顺序，不是完整的项目/经历条目级排序。后续独立题库生成落地时，需要把项目和经历拆成稳定条目，并写入 `interview_questions.source_order`。
- 当前 mock 面试仍是即时 LLM 调用，没有后端 session 状态；“当前简历段落”和“追问轮次”的强约束需要在 mock session 持久化时继续实现。
- Windows/PowerShell 下 Maven 日志仍存在中文显示乱码，属于 TODO P3 的编码治理问题，本次未扩大范围处理。

## 2026-05-24 - 完成数据持久化基础

### 背景

TODO 中 P0 的首个任务是补齐 MySQL 持久化能力。此前任务、材料元数据和解析结果主要保存在内存 Map 中，服务重启后会丢失，`mapper/` 目录也没有实际 Mapper。

### 本次改动

- 新增 MySQL 初始化脚本：`backend/src/main/resources/db/mysql/schema.sql`，覆盖 `users`、`model_configs`、`interview_tasks`、`material_files`、`resume_profiles`、`jd_profiles`、`source_packages`、`knowledge_chunks`、`interview_questions`、`reference_answers`、`mock_sessions`、`answer_records`、`interview_reports`。
- 新增核心 Entity 和 MyBatis-Plus Mapper，当前均使用 `BaseMapper`，暂不引入复杂 XML。
- 新增 `DatabaseInterviewTaskService`，替换 Spring 容器中的内存任务服务，实现任务创建、查询和状态更新落库。
- 改造 `MaterialServiceImpl`，上传材料后将文件元数据写入 `material_files`，列表查询改为从数据库读取。
- 改造 `MaterialParseServiceImpl`，将简历解析结果写入 `resume_profiles`，源码包扫描结果写入 `source_packages`，`GET /parse-result` 改为从数据库恢复结果。
- 新增测试侧 H2 schema 和 `PersistenceIntegrationTest`，验证任务、材料和解析结果确实写入数据库。

### 验证

- 先运行新增持久化测试，确认修复前失败，失败点是数据库表计数仍为 0。
- 完成数据库实现后运行：

```bash
mvn -Dtest=PersistenceIntegrationTest test
```

结果：2 个测试通过，0 失败，0 错误。

- 最后运行完整后端测试：

```bash
mvn test
```

结果：后端测试 17 个通过，0 失败，0 错误。

### 后续注意

- 当前任务只完成数据持久化基础，没有实现异步解析、Redis 进度、独立题库生成、mock session 持久化、评分或报告。
- 当前表主键沿用现有 API 的 UUID 字符串，避免破坏前端和现有接口；后续如要改为 bigint，需要单独规划迁移。
- MySQL 脚本不会自动在生产库执行，部署前需要手动导入或后续引入 Flyway/Liquibase 管理迁移。

## 2026-05-24 - 修复模拟面试重复生成相同题目

### 背景

在模拟面试页中，同一份材料每次重新进入或点击生成下一题时，AI 面试官容易生成一模一样的题目。这个体验不像真实面试，也会让用户感觉系统在读取缓存。

### 排查结论

- 后端 `MockInterviewServiceImpl.generateNextQuestion` 每次请求都会调用 `LlmClient.generate`，没有发现业务层显式缓存。
- 问题根因是：同一个 `taskId`、同一份解析材料、空历史对话或相同历史对话时，拼给 LLM 的 user prompt 完全一致。
- 当模型温度较低，或模型供应商启用了 prompt cache / deterministic output 时，相同输入很容易得到相同输出。

### 本次改动

- 在 `backend/src/main/java/com/interviewlens/service/impl/MockInterviewServiceImpl.java` 的下一题生成 prompt 中加入服务端生成的唯一上下文：
  - `generationRequestId`
  - `generatedAt`
- 在 prompt 中明确声明这是一次新的面试题生成请求，即使材料和历史对话相同，也不要复用上一次开场题或下一题。
- 在 `backend/src/test/java/com/interviewlens/controller/MockInterviewControllerTest.java` 增加回归测试：
  - 连续两次相同请求必须调用两次 `LlmClient.generate`。
  - 两次传给 LLM 的 user prompt 必须包含 `generationRequestId`，并且不能完全相同。

### 验证

- 先运行新增回归测试，确认修复前失败，失败点是两次 prompt 完全一致且不包含 `generationRequestId`。
- 修复后运行新增回归测试通过。
- 最后运行完整后端测试：

```bash
mvn test
```

结果：后端测试 15 个通过，0 失败，0 错误。

### 后续注意

- 当前修复解决的是“请求输入完全相同导致模型稳定复用输出”的问题，不等价于完整的题库去重策略。
- 后续如果要严格控制模拟面试流程，需要把会话持久化，记录已问问题，并在生成下一题时把“已问问题列表、当前简历段落、追问深度、面试阶段”一起传入 LLM。
- 如果后续拆出独立题库生成功能，模拟面试的“即时追问”和题库生成的“批量题目”应使用不同 service、prompt 和数据表。
