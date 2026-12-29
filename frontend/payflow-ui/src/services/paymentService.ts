import apiClient from '../lib/api'

export type PaymentMethod = 'WALLET' | 'UPI'
export type PaymentStatus = 'PENDING' | 'PROCESSING' | 'SUCCESS' | 'FAILED' | 'REQUIRES_RECONCILIATION'

export interface Payment {
  paymentReference: string
  amount: number
  currency: string
  status: PaymentStatus
  description: string
  paymentMethod: PaymentMethod
  createdAt: string
  updatedAt: string
  razorpayKeyId?: string | null
  razorpayOrderId?: string | null
  checkoutUrl?: string | null
}

export interface CreatePaymentRequest {
  amount: number
  currency: string
  description: string
  paymentMethod: PaymentMethod
}

export interface RazorpayVerificationRequest {
  razorpayOrderId: string
  razorpayPaymentId: string
  razorpaySignature: string
}

export async function createPayment(request: CreatePaymentRequest) {
  const response = await apiClient.post<Payment>('/v1/payments', request, {
    headers: { 'Idempotency-Key': crypto.randomUUID() },
  })
  return response.data
}

export async function getUserPayments() {
  const response = await apiClient.get<Payment[]>('/v1/payments/user')
  return response.data
}

export async function getPayment(paymentReference: string) {
  const response = await apiClient.get<Payment>(`/v1/payments/${encodeURIComponent(paymentReference)}`)
  return response.data
}

export async function verifyRazorpayPayment(
  paymentReference: string,
  request: RazorpayVerificationRequest,
) {
  const response = await apiClient.post<Payment>(
    `/v1/payments/${encodeURIComponent(paymentReference)}/verify`,
    request,
  )
  return response.data
}

export interface WalletFundingResponse {
  walletId: number
  publicUserId: string
  balance: number
  currency: string
  createdAt: string
}

export async function addDemoWalletFunds(amount: number) {
  const response = await apiClient.post<WalletFundingResponse>(
    '/v1/wallets/me/demo-funding',
    null,
    {
      params: { amount: amount.toFixed(2) },
      headers: { 'Idempotency-Key': crypto.randomUUID() },
    },
  )
  return response.data
}
