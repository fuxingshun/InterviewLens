# DEV_LOG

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
