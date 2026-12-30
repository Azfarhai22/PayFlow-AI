import axios from 'axios'
import apiClient from '../lib/api'
import { saveAuthSession, type AuthUser } from '../lib/authStorage'

export interface RegisterRequest {
  fullName: string
  email: string
  password: string
}

export interface RegisterResponse {
  id: string
  fullName: string
  email: string
  createdAt: string
}

export interface LoginRequest {
  email: string
  password: string
}

export interface LoginResponse extends AuthUser {
  accessToken: string
  refreshToken: string
  tokenType: string
}

export async function registerUser(
  request: RegisterRequest,
): Promise<RegisterResponse> {
  const response = await apiClient.post<RegisterResponse>(
    '/v1/auth/register',
    request,
  )

  return response.data
}

export async function loginUser(
  request: LoginRequest,
): Promise<LoginResponse> {
  const response = await apiClient.post<LoginResponse>(
    '/v1/auth/login',
    request,
  )

  saveAuthSession(
    response.data.accessToken,
    response.data.refreshToken,
    {
      id: response.data.id,
      fullName: response.data.fullName,
      email: response.data.email,
    },
  )

  return response.data
}

export function getAuthErrorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as
      | { message?: string; detail?: string; title?: string }
      | undefined

    if (data?.detail) return data.detail
    if (data?.message) return data.message
    if (data?.title) return data.title

    if (error.response?.status === 401) {
      return 'Invalid email or password. Please try again.'
    }

    if (error.response?.status === 409) {
      return 'An account with this email already exists.'
    }

    if (error.code === 'ERR_NETWORK') {
      return 'Unable to connect to PayFlow AI. Check that the API Gateway is running on port 8081.'
    }
  }

  return 'Something went wrong. Please try again.'
}
