<template>
  <section class="page-shell">
    <header class="page-heading">
      <div>
        <h1>逐题模拟</h1>
        <p>用于模拟面试官提问、用户作答、AI 追问和评分。当前不包含业务逻辑。</p>
      </div>
      <el-button type="primary" disabled>提交回答</el-button>
    </header>

    <div class="work-panel mock-layout">
      <section>
        <h2>面试官问题</h2>
        <el-empty description="等待题目加载" />
      </section>
      <section>
        <h2>我的回答</h2>
        <el-input type="textarea" :rows="10" disabled placeholder="后续接入作答输入" />
      </section>
    </div>
  </section>
</template>

<style scoped>
.mock-layout {
  display: grid;
  grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.1fr);
  gap: 20px;
}

.mock-layout h2 {
  margin: 0 0 14px;
  font-size: 16px;
}

@media (max-width: 900px) {
  .mock-layout {
    grid-template-columns: 1fr;
  }
}
</style>
