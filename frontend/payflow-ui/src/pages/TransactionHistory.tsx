import { useCallback, useEffect, useMemo, useState } from 'react'
import axios from 'axios'
import { ArrowDownLeft, ArrowUpRight, CreditCard, RefreshCw, Wallet } from 'lucide-react'
import apiClient from '../lib/api'
import { getUserPayments, type Payment } from '../services/paymentService'

interface WalletTransaction {
  id: number
  type: string
  amount: number
  balanceAfter: number
  status: string
  description: string
  createdAt: string
}

interface TransactionPage {
  content: WalletTransaction[]
  totalElements: number
  totalPages: number
  number: number
  size: number
}

type HistoryFilter = 'ALL' | 'WALLET' | 'PAYMENT'

type ActivityItem =
  | { source: 'wallet'; id: string; date: string; amount: number; currency: string; title: string; subtitle: string; status: string; direction: 'credit' | 'debit' }
  | { source: 'payment'; id: string; date: string; amount: number; currency: string; title: string; subtitle: string; status: string; direction: 'payment' }

function formatMoney(amount: number, currency: string) {
  return new Intl.NumberFormat('en-IN', { style: 'currency', currency, minimumFractionDigits: 2 }).format(amount)
}

function formatDate(value: string) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return 'Date unavailable'
  return new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium', timeStyle: 'short' }).format(date)
}

function getErrorMessage(error: unknown) {
  if (axios.isAxiosError(error)) {
    if (error.response?.status === 401) return 'Your session has expired. Please log in again.'
    return error.response?.data?.detail || error.response?.data?.message || 'Unable to load transaction history.'
  }
  return error instanceof Error ? error.message : 'Unable to load transaction history.'
}

function statusClass(status: string) {
  if (status === 'SUCCESS') return 'bg-emerald-500/10 text-emerald-400'
  if (status === 'FAILED') return 'bg-rose-500/10 text-rose-400'
  if (status === 'REQUIRES_RECONCILIATION') return 'bg-amber-500/10 text-amber-300'
  return 'bg-blue-500/10 text-blue-300'
}

export default function TransactionHistory() {
  const [walletTransactions, setWalletTransactions] = useState<WalletTransaction[]>([])
  const [payments, setPayments] = useState<Payment[]>([])
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState('')
  const [filter, setFilter] = useState<HistoryFilter>('ALL')

  const loadHistory = useCallback(async () => {
    const [walletResult, paymentResult] = await Promise.allSettled([
      apiClient.get<TransactionPage>('/v1/wallets/me/transactions?page=0&size=100'),
      getUserPayments(),
    ])

    setError('')
    const failures: string[] = []
    if (walletResult.status === 'fulfilled') {
      setWalletTransactions(walletResult.value.data.content ?? [])
    } else {
      setWalletTransactions([])
      failures.push(getErrorMessage(walletResult.reason))
    }

    if (paymentResult.status === 'fulfilled') {
      setPayments(paymentResult.value)
    } else {
      setPayments([])
      failures.push(getErrorMessage(paymentResult.reason))
    }

    if (failures.length) setError(failures.join(' '))
    setIsLoading(false)
  }, [])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadHistory()
    }, 0)

    return () => window.clearTimeout(timer)
  }, [loadHistory])

  const activities = useMemo<ActivityItem[]>(() => {
    const walletItems: ActivityItem[] = walletTransactions.map((item) => ({
      source: 'wallet',
      id: `wallet-${item.id}`,
      date: item.createdAt,
      amount: item.amount,
      currency: 'INR',
      title: item.description || (item.type === 'CREDIT' ? 'Wallet credit' : 'Wallet debit'),
      subtitle: `Wallet · ${item.type}`,
      status: item.status,
      direction: item.type.toUpperCase() === 'CREDIT' ? 'credit' : 'debit',
    }))
    const paymentItems: ActivityItem[] = payments.map((item) => ({
      source: 'payment',
      id: `payment-${item.paymentReference}`,
      date: item.createdAt,
      amount: item.amount,
      currency: item.currency,
      title: item.description || 'Payment',
      subtitle: `Payment · ${item.paymentMethod} · ${item.paymentReference}`,
      status: item.status,
      direction: 'payment',
    }))
    return [...walletItems, ...paymentItems].sort((a, b) => new Date(b.date).getTime() - new Date(a.date).getTime())
  }, [walletTransactions, payments])

  const visibleActivities = activities.filter((item) =>
    filter === 'ALL' || (filter === 'WALLET' ? item.source === 'wallet' : item.source === 'payment'),
  )

  return (
    <div className="mx-auto max-w-[1500px] space-y-7">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-sm text-slate-400">Account activity</p>
          <h1 className="mt-1 text-2xl font-semibold tracking-tight sm:text-3xl">Transaction history</h1>
          <p className="mt-2 text-sm text-slate-400">Wallet ledger entries and payment records from your account.</p>
        </div>
        <button type="button" onClick={() => void loadHistory()} disabled={isLoading} className="inline-flex items-center gap-2 rounded-xl border border-white/10 bg-[#101A33] px-4 py-2.5 text-sm text-slate-200 transition hover:bg-[#18233e] disabled:opacity-50">
          <RefreshCw size={16} className={isLoading ? 'animate-spin' : ''} /> Refresh
        </button>
      </header>

      <div className="rounded-xl border border-cyan-500/20 bg-cyan-500/5 p-4 text-sm text-cyan-200">
        Wallet transactions and payment records are shown as separate record types. A wallet payment may appear in both lists because one is the payment record and the other is the wallet ledger debit.
      </div>

      {error && <div role="alert" className="rounded-xl border border-rose-500/20 bg-rose-500/10 p-4 text-sm text-rose-300">{error}</div>}

      <section className="overflow-hidden rounded-2xl border border-white/[0.07] bg-[#101A33]">
        <div className="flex flex-col gap-4 border-b border-white/[0.06] px-5 py-4 sm:flex-row sm:items-center sm:justify-between sm:px-6">
          <div><h2 className="font-semibold">All activity</h2><p className="mt-1 text-xs text-slate-400">{visibleActivities.length} records shown · newest first</p></div>
          <div className="flex flex-wrap gap-2" aria-label="Filter transaction history">
            {([
              ['ALL', 'All activity'],
              ['WALLET', 'Wallet ledger'],
              ['PAYMENT', 'Payments'],
            ] as const).map(([value, label]) => (
              <button key={value} type="button" onClick={() => setFilter(value)} aria-pressed={filter === value}
                className={`rounded-lg border px-3 py-2 text-xs font-medium transition ${filter === value ? 'border-violet-400/40 bg-violet-500/15 text-violet-200' : 'border-white/10 text-slate-400 hover:bg-white/5'}`}>
                {label} ({value === 'ALL' ? activities.length : value === 'WALLET' ? walletTransactions.length : payments.length})
              </button>
            ))}
          </div>
        </div>

        {isLoading ? (
          <p className="py-14 text-center text-sm text-slate-400">Loading transaction history…</p>
         ) : visibleActivities.length === 0 ? (
          <div className="py-14 text-center text-sm text-slate-400">No records found for this filter.</div>
        ) : (
          <div className="divide-y divide-white/[0.06]">
            {visibleActivities.map((item) => (
              <div key={item.id} className="flex flex-wrap items-center justify-between gap-3 px-5 py-4 sm:px-6">
                <div className="flex min-w-0 items-center gap-3">
                  <div className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl ${item.direction === 'credit' ? 'bg-emerald-500/10 text-emerald-400' : item.direction === 'debit' ? 'bg-rose-500/10 text-rose-400' : 'bg-violet-500/10 text-violet-300'}`}>
                    {item.direction === 'credit' ? <ArrowDownLeft size={18} /> : item.direction === 'debit' ? <ArrowUpRight size={18} /> : item.source === 'payment' ? <CreditCard size={18} /> : <Wallet size={18} />}
                  </div>
                  <div className="min-w-0">
                    <p className="truncate text-sm font-medium text-white">{item.title}</p>
                    <p className="mt-1 truncate text-xs text-slate-400">{item.subtitle}</p>
                    <p className="mt-1 text-xs text-slate-500">{formatDate(item.date)}</p>
                  </div>
                </div>
                <div className="w-full shrink-0 pl-[52px] text-left sm:w-auto sm:pl-0 sm:text-right">
                  <p className="text-sm font-semibold text-white">{formatMoney(item.amount, item.currency)}</p>
                  <span className={`mt-1 inline-block rounded-full px-2 py-1 text-[10px] font-semibold ${statusClass(item.status)}`}>{item.status === 'REQUIRES_RECONCILIATION' ? 'STILL VERIFYING' : item.status.replaceAll('_', ' ')}</span>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  )
}
