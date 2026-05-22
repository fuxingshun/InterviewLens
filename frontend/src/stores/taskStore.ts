import { defineStore } from 'pinia'

export const useTaskStore = defineStore('task', {
  state: () => ({
    currentTaskId: undefined as string | undefined,
  }),
  actions: {
    setCurrentTask(taskId: string) {
      this.currentTaskId = taskId
    },
  },
})
