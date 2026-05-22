<template>
  <section class="page-shell">
    <header class="page-heading">
      <div>
        <h1>解析进度</h1>
        <p>展示简历、源码包和 JD 的解析阶段。当前仅保留状态布局，业务解析后续接入。</p>
      </div>
      <el-tag type="info">Scaffold</el-tag>
    </header>

    <div class="work-panel">
      <el-steps :active="1" finish-status="success">
        <el-step title="材料上传" />
        <el-step title="文本解析" />
        <el-step title="项目摘要" />
        <el-step title="准备就绪" />
      </el-steps>
    </div>
  </section>
</template>
