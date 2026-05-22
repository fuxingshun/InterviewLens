import { request } from './request'

export function getBackendHealth() {
  return request.get('/health')
}
