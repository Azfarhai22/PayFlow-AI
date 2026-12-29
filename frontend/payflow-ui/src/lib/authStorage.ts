const ACCESS_TOKEN_KEY = 'payflow.accessToken'
const REFRESH_TOKEN_KEY = 'payflow.refreshToken'
const USER_KEY = 'payflow.user'

export interface AuthUser {
  id: string
  fullName: string
  email: string
}

export function saveAuthSession(
  accessToken: string,
  refreshToken: string,
  user: AuthUser,
) {
  sessionStorage.setItem(ACCESS_TOKEN_KEY, accessToken)
  sessionStorage.setItem(REFRESH_TOKEN_KEY, refreshToken)
  sessionStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function getAccessToken() {
  return sessionStorage.getItem(ACCESS_TOKEN_KEY)
}

export function getRefreshToken() {
  return sessionStorage.getItem(REFRESH_TOKEN_KEY)
}

export function getStoredUser(): AuthUser | null {
  const value = sessionStorage.getItem(USER_KEY)

  if (!value) return null

  try {
    return JSON.parse(value) as AuthUser
  } catch {
    sessionStorage.removeItem(USER_KEY)
    return null
  }
}

export function clearAuthSession() {
  sessionStorage.removeItem(ACCESS_TOKEN_KEY)
  sessionStorage.removeItem(REFRESH_TOKEN_KEY)
  sessionStorage.removeItem(USER_KEY)
}
