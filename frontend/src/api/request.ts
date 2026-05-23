import axios from 'axios'

export const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api',
  timeout: 600000,
})

request.interceptors.response.use(
  (response) => response,
  (error) => Promise.reject(error),
)
