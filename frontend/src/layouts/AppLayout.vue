<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import {
  DataAnalysis,
  DocumentChecked,
  Files,
  Monitor,
  Operation,
  Setting,
  UploadFilled,
} from '@element-plus/icons-vue'

const route = useRoute()

const activeMenu = computed(() => {
  if (route.name === 'question-detail') {
    return 'workspace'
  }
  return String(route.name ?? 'upload')
})

const navItems = [
  { name: 'upload', label: '上传中心', path: '/', icon: UploadFilled },
  { name: 'parse-progress', label: '解析进度', path: '/parse-progress', icon: Operation },
  { name: 'workspace', label: '准备工作台', path: '/workspace', icon: Files },
  { name: 'mock-interview', label: '逐题模拟', path: '/mock-interview', icon: Monitor },
  { name: 'report', label: '准备报告', path: '/report', icon: DataAnalysis },
  { name: 'settings', label: '系统设置', path: '/settings', icon: Setting },
]
</script>

<template>
  <div class="app-layout">
    <aside class="sidebar">
      <RouterLink class="brand" to="/">
        <DocumentChecked class="brand-icon" />
        <span>InterviewLens</span>
      </RouterLink>

      <el-menu :default-active="activeMenu" class="side-menu" router>
        <el-menu-item
          v-for="item in navItems"
          :key="item.name"
          :index="item.name"
          :route="item.path"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </el-menu-item>
      </el-menu>
    </aside>

    <main class="content">
      <RouterView />
    </main>
  </div>
</template>

<style scoped>
.app-layout {
  display: grid;
  grid-template-columns: 248px minmax(0, 1fr);
  min-height: 100vh;
}

.sidebar {
  position: sticky;
  top: 0;
  height: 100vh;
  border-right: 1px solid #151512;
  background: var(--app-sidebar);
  color: #f6f3ec;
  padding: 22px 14px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 10px 22px;
  font-size: 19px;
  font-weight: 780;
}

.brand-icon {
  width: 26px;
  height: 26px;
  color: #78d4c8;
}

.side-menu {
  border-right: 0;
  background: transparent;
}

.side-menu :deep(.el-menu-item) {
  height: 44px;
  margin: 4px 0;
  border-radius: 6px;
  color: #d9d2c5;
}

.side-menu :deep(.el-menu-item.is-active) {
  background: #f6f3ec;
  color: var(--app-ink);
  font-weight: 700;
}

.side-menu :deep(.el-menu-item:hover) {
  background: var(--app-sidebar-soft);
  color: #fffdf7;
}

.content {
  min-width: 0;
  padding: 34px;
}

@media (max-width: 760px) {
  .app-layout {
    grid-template-columns: 1fr;
  }

  .sidebar {
    position: relative;
    height: auto;
  }

  .content {
    padding: 20px;
  }
}
</style>
