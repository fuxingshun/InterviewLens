# InterviewLens

InterviewLens 是一个面向程序员求职者的个人面试准备网站。用户上传简历、项目源码包和可选 JD 后，系统从技术面试官视角生成面试题、追问、参考答案、逐题模拟评分和面试准备报告，帮助用户围绕真实项目和岗位要求做针对性复盘。

当前 MVP 聚焦 Java 后端、AI 应用开发和 AI Agent 开发方向，不包含企业后台、团队协作、多租户 SaaS、付费套餐或招聘方管理能力。

## 核心能力

- 材料上传：支持简历、源码 zip 和可选 JD 文本或文件。
- 材料解析：提取简历结构、源码摘要、技术栈、风险提示和 JD 摘要。
- 题库生成：基于简历、源码摘要和 JD 生成 Markdown 面试题库与参考答案。
- 逐题模拟：文本式 1v1 模拟面试，按简历顺序推进问题和追问。
- 评分报告：结束模拟后统一评分，输出高风险问题、能力短板和优化建议。
- 历史任务：主页展示最近任务，可回到题库、解析结果、模拟面试或报告。

## 技术栈

前端：

- Vue 3
- TypeScript
- Vite
- Vue Router
- Pinia
- Element Plus
- Axios
- ECharts
- Markdown 渲染与代码高亮

后端：

- Java 21
- Spring Boot 3
- Spring Web MVC
- Spring Validation
- Spring Security
- MyBatis-Plus
- MySQL 8.x
- Redis 7.x
- Spring AI
- Apache Tika
- OpenAI-compatible 模型接口

## 项目结构

```text
InterviewLens/
  PRD.md
  TECH_DESIGN.md
  TODO.md
  DEV_LOG.md
  frontend/          # Vue 3 前端
  backend/           # Spring Boot 后端
  storage/           # 本地上传、解压和生成文件目录
  docs/              # 项目文档
```

## 本地运行

### 1. 准备依赖

- Node.js 20+
- Java 21
- Maven 3.9+
- MySQL 8.x
- Redis 7.x

### 2. 初始化数据库

创建数据库后导入表结构：

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS interview_lens DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
mysql -u root -p interview_lens < backend/src/main/resources/db/mysql/schema.sql
```

### 3. 配置后端环境变量

至少设置数据库密码和模型凭证。也可以通过系统环境变量或 IDE 运行配置注入。

```bash
INTERVIEWLENS_DB_USERNAME=root
INTERVIEWLENS_DB_PASSWORD=your_mysql_password
INTERVIEWLENS_LLM_MODEL_NAME=your_model_name
SPRING_AI_OPENAI_API_KEY=your_api_key
SPRING_AI_OPENAI_BASE_URL=https://your-openai-compatible-endpoint
```

不要把真实 API Key、数据库密码或简历材料提交到仓库。

### 4. 启动后端

```bash
cd backend
mvn spring-boot:run
```

默认服务地址：`http://localhost:8080`

### 5. 启动前端

```bash
cd frontend
npm install
npm run dev
```

默认前端地址：`http://localhost:5173`

## 常用命令

```bash
# 前端构建
cd frontend && npm run build

# 后端测试
cd backend && mvn test
```

## 安全说明

- 上传文件会经过类型、大小、后缀和 zip 路径穿越防护校验。
- 源码解析默认跳过 `.env`、密钥、证书、token、password 命名文件，以及 `.git`、`node_modules`、`target`、`build`、`dist` 等目录。
- 日志和 AI 摘要不应展示简历全文、源码全文、API Key、token 或 password。
- 调用第三方模型前，应明确知晓上传材料会发送给对应模型服务商。

## 当前状态

项目已具备 MVP 主链路雏形：上传材料、解析材料、生成 Markdown 题库、文本模拟面试、结束后生成评分报告。模型配置页、API Key 加密存储、报告流式输出和更完整的历史管理仍在后续计划中。
