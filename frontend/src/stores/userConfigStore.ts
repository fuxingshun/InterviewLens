import { defineStore } from 'pinia'

export const useUserConfigStore = defineStore('userConfig', {
  state: () => ({
    modelName: '',
    streaming: true,
  }),
})
