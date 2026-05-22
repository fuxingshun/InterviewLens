import { defineStore } from 'pinia'

export const useInterviewStore = defineStore('interview', {
  state: () => ({
    currentSessionId: undefined as string | undefined,
  }),
})
