<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listMaterials } from '../api/material'
import { getTask } from '../api/task'
import type { MaterialFile } from '../types/material'
import type { InterviewTask } from '../types/task'
import { formatFileSize } from '../utils/file'

const route = useRoute()
const task = ref<InterviewTask | null>(null)
const materials = ref<MaterialFile[]>([])
const loading = ref(false)

const taskId = computed(() => String(route.query.taskId ?? ''))
const stepActive = computed(() => {
  switch (task.value?.status) {
    case 'UPLOADED':
      return 1
    case 'PARSING':
      return 2
    case 'READY':
    case 'GENERATING':
    case 'COMPLETED':
      return 4
    default:
      return 0
  }
})

onMounted(() => {
  void loadTask()
})

async function loadTask() {
  if (!taskId.value) return

  try {
    loading.value = true
    const [taskResponse, materialResponse] = await Promise.all([getTask(taskId.value), listMaterials(taskId.value)])
    task.value = taskResponse
    materials.value = materialResponse
  } catch {
    ElMessage.error('任务状态加载失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <section class="page-shell">
    <header class="page-heading">
      <div>
        <h1>解析进度</h1>
        <p>{{ task?.taskName ?? '展示简历、源码包和 JD 的解析阶段。' }}</p>
      </div>
      <el-tag :type="task?.status === 'FAILED' ? 'danger' : 'info'">{{ task?.status ?? 'NO_TASK' }}</el-tag>
    </header>

    <div v-loading="loading" class="work-panel">
      <el-steps :active="stepActive" finish-status="success">
        <el-step title="材料上传" />
        <el-step title="文本解析" />
        <el-step title="项目摘要" />
        <el-step title="准备就绪" />
      </el-steps>

      <el-divider />

      <el-table v-if="materials.length" :data="materials" size="large">
        <el-table-column prop="originalName" label="文件名" min-width="220" />
        <el-table-column prop="fileType" label="类型" width="140" />
        <el-table-column label="大小" width="120">
          <template #default="{ row }">{{ formatFileSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column prop="parseStatus" label="解析状态" width="140" />
      </el-table>

      <el-empty v-else description="暂无上传材料" />
    </div>
  </section>
</template>
