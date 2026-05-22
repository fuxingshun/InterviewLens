<template>
  <section class="page-shell">
    <header class="page-heading">
      <div>
        <h1>系统设置</h1>
        <p>配置 OpenAI-compatible 模型连接和生成参数。当前表单只用于占位，不保存数据。</p>
      </div>
      <el-button type="primary" disabled>保存配置</el-button>
    </header>

    <div class="work-panel settings-form">
      <el-form label-position="top">
        <el-form-item label="API Base URL">
          <el-input disabled placeholder="https://api.example.com/v1" />
        </el-form-item>
        <el-form-item label="API Key">
          <el-input disabled type="password" placeholder="sk-..." />
        </el-form-item>
        <el-form-item label="模型名称">
          <el-input disabled placeholder="model-name" />
        </el-form-item>
      </el-form>
    </div>
  </section>
</template>

<style scoped>
.settings-form {
  max-width: 720px;
}
</style>
