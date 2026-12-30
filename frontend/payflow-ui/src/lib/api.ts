import axios from 'axios'
import { clearAuthSession, getAccessToken } from './authStorage'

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

apiClient.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      const requestPath = error.config?.url?.split('?')[0]
      const isPublicAuthRequest =
        requestPath !== undefined && publicAuthEndpoints.has(requestPath)

      if (!isPublicAuthRequest && getAccessToken()) {
        clearAuthSession()

        if (window.location.pathname !== '/login') {
          window.location.replace('/login?session=expired')
        }
      }
    }

    return Promise.reject(error)
  },
)

export default apiClient
