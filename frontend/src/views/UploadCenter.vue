<template>
  <section class="page-shell">
    <header class="page-heading">
      <div>
        <h1>上传中心</h1>
        <p>创建一次面试准备任务的入口。当前页面只提供框架占位，后续再接入文件上传、JD 输入和任务创建。</p>
      </div>
      <el-button type="primary" disabled>开始解析</el-button>
    </header>

    <div class="work-panel upload-grid">
      <el-upload drag disabled>
        <el-icon class="upload-icon"><UploadFilled /></el-icon>
        <div>简历文件</div>
      </el-upload>
      <el-upload drag disabled>
        <el-icon class="upload-icon"><FolderOpened /></el-icon>
        <div>项目源码包</div>
      </el-upload>
      <el-input type="textarea" :rows="8" disabled placeholder="目标岗位 JD（可选）" />
    </div>
  </section>
</template>

<script setup lang="ts">
import { FolderOpened, UploadFilled } from '@element-plus/icons-vue'
</script>

<style scoped>
.upload-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.upload-icon {
  margin-bottom: 10px;
  font-size: 28px;
  color: var(--app-accent);
}

@media (max-width: 1000px) {
  .upload-grid {
    grid-template-columns: 1fr;
  }
}
</style>
