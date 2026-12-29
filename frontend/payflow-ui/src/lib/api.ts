import axios from 'axios'
import { getAccessToken } from './authStorage'

const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  headers: {
    'Content-Type': 'application/json',
  },
})

const publicAuthEndpoints = new Set([
  '/v1/auth/register',
  '/v1/auth/login',
  '/v1/auth/refresh',
  '/v1/auth/logout',
])

apiClient.interceptors.request.use((config) => {
  const requestPath = config.url?.split('?')[0]

  if (requestPath && publicAuthEndpoints.has(requestPath)) {
    delete config.headers.Authorization
    return config
  }

  const accessToken = getAccessToken()

  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`
  }

  return config
})

export default apiClient
