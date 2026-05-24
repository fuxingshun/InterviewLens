# DEV_LOG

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
