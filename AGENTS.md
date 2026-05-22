# AGENTS.md

## 项目概述

InterviewLens 是一个面向程序员求职者的个人面试准备网站。用户上传简历、项目源码包和可选 JD 后，系统从资深技术面试官视角生成面试题、追问、STAR 参考答案、逐题模拟评分和面试准备报告。

MVP 重点服务 Java 后端、AI 应用开发、AI Agent 开发方向的个人求职准备，不做企业后台、团队协作、多租户 SaaS、付费套餐或招聘方管理能力。

开发时优先阅读并遵守：

- `PRD.md`：产品范围、核心流程、功能优先级、界面要求、非功能需求。
- `TECH_DESIGN.md`：技术选型、项目结构、数据模型、关键技术点、接口能力草案。

核心闭环：

```text
上传简历/源码包/可选 JD
-> 解析材料
-> 生成题库和参考答案
-> 逐题模拟作答
-> AI 追问、评分、建议
-> 生成面试准备报告
```

## 技术栈约定

前端：

- Vue 3
- TypeScript
- Vite
- Vue Router
- Pinia
- Element Plus
- Axios
- ECharts
- Markdown 渲染和代码高亮组件

后端：

- Java 21 优先，必要时可使用 Java 17
- Spring Boot
- Maven
- Spring Web MVC
- Spring Validation
- Spring Security
- MyBatis-Plus
- MySQL 8.x
- Redis 7.x
- Spring AI 作为 MVP 默认 AI 编排层
- LangChain4j 作为后续 Agent 能力扩展点

模型接入：

- 默认使用 OpenAI-compatible API。
- 模型配置包括 `baseUrl`、`apiKey`、`modelName`、`temperature`、`maxTokens`、`streaming`。
- 业务代码必须依赖内部统一 `LlmClient` 抽象，不直接绑定具体模型供应商 SDK。

文档查询规范：

<!-- context7 -->
当需要查询库、框架、SDK、API、CLI 工具或云服务的用法时，必须优先使用 Context7 MCP 获取当前文档。即使是 React、Vue、Spring Boot、Spring AI、MyBatis-Plus、Redis、MySQL 等常见技术，也不要只依赖记忆。

步骤：

1. 先用 `resolve-library-id` 按库名和当前问题解析 Context7 library ID，除非用户已经提供 `/org/project` 格式的精确 ID。
2. 按名称匹配、描述相关性、代码片段数量、来源可信度和 benchmark score 选择最合适的库。
3. 使用 `query-docs` 查询完整问题。
4. 基于获取到的官方或当前文档回答和实现。

不要为了普通重构、业务逻辑调试、代码审查或从零写脚本而使用 Context7。
<!-- context7 -->

## 项目结构规范

仓库推荐结构：

```text
InterviewLens/
  PRD.md
  TECH_DESIGN.md
  AGENTS.md
  frontend/
  backend/
  storage/
  docs/
```

前端代码放在 `frontend/`：

```text
frontend/src/
  api/
  assets/
  components/
  layouts/
  router/
  stores/
  types/
  views/
  utils/
```

后端代码放在 `backend/`，采用 Maven 和经典分层结构：

```text
backend/
  pom.xml
  src/main/java/com/interviewlens/
    common/
    config/
    controller/
    service/
      impl/
    mapper/
    entity/
    dto/
      request/
      response/
      llm/
    enums/
    security/
    llm/
    parser/
    storage/
  src/main/resources/
    application.yml
    mapper/
    prompts/
  src/test/java/com/interviewlens/
```

后端调用链必须保持：

```text
Controller -> Service -> Mapper -> MySQL
Service -> LlmClient / FileStorageService / TaskProgressService / Redis
```

禁止：

- Controller 直接访问 Mapper。
- Controller 直接拼接 Prompt。
- 前端直接访问文件存储目录。
- 业务模块直接依赖具体模型供应商 SDK。
- 日志打印简历全文、源码全文、API Key、token、password。

## 开发规范

### 后端开发

- 使用 Maven 管理依赖、插件、构建和测试生命周期。
- Controller 只负责 HTTP 入参、鉴权上下文、基础校验和响应包装。
- Service 承载业务流程、事务边界、文件解析、AI 调用、跨表编排。
- Mapper 只负责数据访问，优先使用 MyBatis-Plus BaseMapper，复杂 SQL 放到 `src/main/resources/mapper/*.xml`。
- Entity 与数据库表结构对应，不直接作为外部 API 响应对象。
- DTO 分为 request、response、llm，避免接口对象、数据库对象、模型结构化输出混用。
- Prompt 模板放在 `src/main/resources/prompts/`，不要硬编码在业务逻辑中。
- 长任务必须异步化，包括文件解析、源码摘要、题库生成、报告生成。
- 任务进度短期状态放 Redis，最终状态和结果落 MySQL。
- 流式输出优先使用 SSE。

### 前端开发

- 页面优先对应 PRD 中的主要视图：上传中心、解析进度页、工作台、题目详情页、逐题模拟页、报告页、设置页。
- `api/` 只封装请求，不写页面业务逻辑。
- `stores/` 保存跨页面状态，例如当前任务、模拟会话、用户模型配置。
- `types/` 与后端 DTO 字段语义保持一致。
- 生成中、解析中、失败、可重试等状态必须有明确 UI 反馈。
- 长文本 AI 输出需要支持复制；流式输出需要处理连接中断、失败和重试。
- 界面风格保持开发者工具/工作台风格，高信息密度、少营销装饰。

## 数据模型规范

MVP 核心数据对象包括：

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

设计要求：

- 所有业务表应包含主键、创建时间、更新时间；有软删除需求时增加删除标记。
- JSON 字段仅用于结构灵活、查询频率低的内容；高频筛选字段必须独立列。
- 文件表只保存元数据和存储路径，不把大文件内容写入 MySQL。
- LLM 生成结果需要保存模型名称、生成时间和必要的追踪信息，便于排错。
- API Key 只能保存密文，不得保存明文。

## 测试要求

后端测试：

- Service 层核心业务必须有单元测试。
- 文件上传、Zip 解压、敏感文件过滤、路径穿越防护必须有测试。
- 简历解析、JD 解析、源码摘要应有典型样例测试。
- 题库生成、答案生成、评分报告应对 LLM 输出解析和异常重试做测试。
- Mapper 层复杂 SQL 需要集成测试或至少覆盖关键查询条件。

前端测试：

- 上传表单校验、任务状态切换、题库筛选、模拟面试提交流程需要测试。
- SSE 或流式输出逻辑需要覆盖正常结束、失败、手动关闭场景。
- 关键页面需要覆盖空状态、加载中、错误状态、无权限或配置缺失状态。

验收测试：

- 主流程必须可闭环：上传材料 -> 解析材料 -> 生成题库和答案 -> 逐题模拟 -> 生成报告。
- MVP P0 功能完成前，不优先开发 V1.1+ 能力。
- 安全和隐私相关要求不能作为后续优化项延后。

## 代码风格

通用：

- 命名清晰，避免缩写和含糊词。
- 业务状态使用枚举，不使用散落的字符串常量。
- 复杂流程拆分为可测试的小服务。
- 注释只解释复杂意图和关键约束，不重复代码表面含义。
- 不做与当前任务无关的大规模重构。

Java：

- 类名使用 PascalCase。
- 方法和变量使用 camelCase。
- 常量使用 UPPER_SNAKE_CASE。
- Controller 方法返回统一响应结构。
- Service 接口和实现分离，实现在 `service/impl/`。
- Mapper 命名与 Entity 对应，例如 `InterviewTaskMapper` 对应 `InterviewTask`。
- 异常使用统一业务异常和全局异常处理，不在 Controller 中散落 try/catch。

Vue / TypeScript：

- 组件名使用 PascalCase。
- 文件名与组件名保持一致。
- 组合式 API 优先。
- API 类型、表单类型、响应类型放入 `types/`。
- 请求错误统一处理，不在每个页面重复写错误解析。
- 避免在组件中堆积复杂业务逻辑，必要时抽到 composable、store 或 util。

SQL：

- 表名使用小写下划线复数形式。
- 字段名使用小写下划线。
- 外键字段使用 `{entity}_id`。
- 高频筛选字段建立索引，例如 `task_id`、`user_id`、`status`、`question_type`。

## 安全和隐私注意事项

- 上传文件必须校验类型、大小、后缀、MIME 和文件头。
- Zip 解压必须校验解压后的真实路径，防止 Zip Slip。
- 默认跳过 `.env`、密钥、证书、token、password 命名文件，以及 `.git`、`node_modules`、`target`、`build`、`dist` 等目录。
- 源码摘要中不得展示敏感原文，只能提示风险类型。
- 调用第三方模型前应提示用户材料会发送给模型服务商。
- 删除任务时，应删除关联数据库记录、上传文件、解压文件和生成结果。
- 生产环境必须启用 HTTPS。
- 不得将用户简历、源码、JD 用于模型训练，除非用户明确授权。

## AI 和 Prompt 规范

- 题库生成、答案生成、追问、评分、报告必须使用不同 Prompt 模板。
- 项目经历类和行为面试类问题优先使用 STAR 结构。
- 技术类问题建议采用“定义 -> 核心机制 -> 项目关联 -> 常见坑点 -> 总结”结构。
- 评分维度固定为：完整度、技术准确性、项目一致性、表达结构、业务理解、深度、JD 匹配度。
- 结构化输出必须做服务端校验；校验失败允许有限重试。
- 不要把完整源码包塞进 Prompt，应通过知识片段检索和上下文压缩提供材料。
- 所有 AI 生成内容都应在 UI 中标记“AI 生成，仅供参考”。

## 当前阶段注意事项

- 当前仓库主要包含产品和技术设计文档，尚未生成前后端工程。
- 在正式开发前，先确认 `PRD.md` 和 `TECH_DESIGN.md` 是否需要更新。
- 若开始开发，优先实现 MVP P0：材料上传、解析、题库生成、答案生成、逐题模拟、模型配置、安全限制。
- 不要提前实现企业后台、团队协作、支付、多租户、语音模拟、联网搜索增强等后续版本能力。
- 如果实现细节与文档冲突，先更新设计文档，再改代码。
