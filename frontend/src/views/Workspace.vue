<template>
  <section class="page-shell">
    <header class="page-heading">
      <div>
        <h1>准备工作台</h1>
        <p>题库、分类、优先级和准备进度的集中区域。当前为框架占位。</p>
      </div>
      <el-button type="primary" disabled>生成题库</el-button>
    </header>

    <div class="placeholder-grid">
      <div class="metric-tile">
        <strong>题目总数</strong>
        <span>--</span>
      </div>
      <div class="metric-tile">
        <strong>高优先级</strong>
        <span>--</span>
      </div>
      <div class="metric-tile">
        <strong>完成进度</strong>
        <span>--</span>
      </div>
    </div>

    <div class="work-panel">
      <el-table :data="[]" empty-text="题库生成能力将在后续业务开发中接入">
        <el-table-column prop="title" label="题目" />
        <el-table-column prop="type" label="类型" width="180" />
        <el-table-column prop="priority" label="优先级" width="120" />
      </el-table>
    </div>
  </section>
</template>
