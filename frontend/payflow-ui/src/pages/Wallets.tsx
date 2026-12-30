import { useCallback, useEffect, useState } from 'react'
import axios from 'axios'
import {
  ArrowDownLeft,
  ArrowUpRight,
  RefreshCw,
  Wallet as WalletIcon,
  Plus,
  Clock3,
  CircleAlert,
} from 'lucide-react'
import apiClient from '../lib/api'

interface WalletData {
  walletId: number
  publicUserId: string
  balance: number
  currency: string
  createdAt: string
}

interface WalletTransaction {
  id: number
  walletId: number
  publicUserId: string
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

function formatMoney(amount: number, currency = 'INR') {
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency,
    minimumFractionDigits: 2,
  }).format(amount)
}


function formatDate(value: string) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('en-IN', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date)
}

function getErrorMessage(error: unknown) {
  if (axios.isAxiosError(error)) {
    const status = error.response?.status
    if (status === 401) return 'Your session has expired. Please log in again.'
    if (status === 404) return 'Wallet not found for this account.'
    return error.response?.data?.detail
      || error.response?.data?.message
      || 'Unable to load wallet data. Please try again.'
  }
  return 'Something went wrong while loading your wallet.'
}

function Wallets() {
  const [wallet, setWallet] = useState<WalletData | null>(null)
  const [transactions, setTransactions] = useState<WalletTransaction[]>([])
  const [isLoading, setIsLoading] = useState(true)
  const [isCreating, setIsCreating] = useState(false)
  const [error, setError] = useState('')
  const [walletMissing, setWalletMissing] = useState(false)
  const [currentPage, setCurrentPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)

  const loadWallet = useCallback(async (page = 0) => {
    const [walletResult, transactionsResult] = await Promise.allSettled([
      apiClient.get<WalletData>('/v1/wallets/me'),
      apiClient.get<TransactionPage>('/v1/wallets/me/transactions?page=' + page + '&size=10'),
    ])

    setError('')
    setWalletMissing(false)

    if (walletResult.status === 'fulfilled') {
      setWallet(walletResult.value.data)
    } else {
      setWallet(null)
      if (axios.isAxiosError(walletResult.reason) && walletResult.reason.response?.status === 404) {
        setWalletMissing(true)
      } else {
        setError(getErrorMessage(walletResult.reason))
      }
    }

    if (transactionsResult.status === 'fulfilled') {
      setTransactions(transactionsResult.value.data.content ?? [])
      setCurrentPage(transactionsResult.value.data.number ?? page)
      setTotalPages(transactionsResult.value.data.totalPages ?? 0)
      setTotalElements(transactionsResult.value.data.totalElements ?? 0)
    } else {
      setTransactions([])
      setCurrentPage(0)
      setTotalPages(0)
      setTotalElements(0)
      if (!(axios.isAxiosError(transactionsResult.reason) && transactionsResult.reason.response?.status === 404)) {
        setError((current) => current || getErrorMessage(transactionsResult.reason))
      }
    }

    setIsLoading(false)
  }, [])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadWallet(0)
    }, 0)

    return () => window.clearTimeout(timer)
  }, [loadWallet])

  const createWallet = async () => {
    setIsCreating(true)
    setError('')
    try {
      await apiClient.post<WalletData>('/v1/wallets/me')
      await loadWallet()
    } catch (requestError) {
      setError(getErrorMessage(requestError))
    } finally {
      setIsCreating(false)
    }
  }

  return (
    <div className="mx-auto max-w-[1500px] space-y-7">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-sm text-slate-400">Your account</p>
          <h1 className="mt-1 text-2xl font-semibold tracking-tight sm:text-3xl">Wallet overview</h1>
          <p className="mt-2 text-sm text-slate-400">Your live wallet balance and recent wallet activity.</p>
        </div>
        <button
          type="button"
          onClick={() => void loadWallet()}
          disabled={isLoading}
          className="inline-flex items-center gap-2 rounded-xl border border-white/10 bg-[#101A33] px-4 py-2.5 text-sm text-slate-200 transition hover:bg-[#18233e] disabled:opacity-50"
        >
          <RefreshCw size={16} className={isLoading ? 'animate-spin' : ''} />
          Refresh
        </button>
      </div>

      {error && (
        <div role="alert" className="flex items-start gap-3 rounded-xl border border-rose-500/20 bg-rose-500/10 p-4 text-sm text-rose-300">
          <CircleAlert size={18} className="mt-0.5 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {isLoading ? (
        <div className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-8 text-sm text-slate-400">
          Loading wallet information…
        </div>
      ) : walletMissing ? (
        <div className="rounded-2xl border border-white/[0.07] bg-[#101A33] px-6 py-12 text-center">
          <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-violet-500/15 text-violet-300">
            <WalletIcon size={26} />
          </div>
          <h2 className="mt-5 text-xl font-semibold">No wallet found</h2>
          <p className="mx-auto mt-2 max-w-md text-sm leading-6 text-slate-400">
            This account does not have a wallet yet. Create one to start using wallet features.
          </p>
          <button
            type="button"
            onClick={() => void createWallet()}
            disabled={isCreating}
            className="mt-6 inline-flex items-center gap-2 rounded-xl bg-gradient-to-r from-violet-600 to-blue-500 px-5 py-3 text-sm font-semibold text-white transition hover:brightness-110 disabled:opacity-50"
          >
            <Plus size={17} />
            {isCreating ? 'Creating wallet…' : 'Create wallet'}
          </button>
        </div>
      ) : wallet ? (
        <>
          <section className="grid gap-4">
            <div className="rounded-2xl border border-violet-400/20 bg-gradient-to-br from-[#182044] to-[#101A33] p-6">
              <div className="flex items-center justify-between">
                <p className="text-sm text-slate-300">Available wallet balance</p>
                <div className="rounded-xl bg-violet-500/15 p-2.5 text-violet-300">
                  <WalletIcon size={20} />
                </div>
              </div>
              <h2 className="mt-6 text-3xl font-semibold tracking-tight sm:text-4xl">
                {formatMoney(wallet.balance, wallet.currency)}
              </h2>
              <div className="mt-5 flex flex-wrap gap-x-6 gap-y-2 text-xs text-slate-400">
                <span>Currency: {wallet.currency}</span>
              </div>
            </div>
          </section>

          <section className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-5 sm:p-6">
            <div className="flex items-center justify-between gap-3">
              <div>
                <h2 className="font-semibold">Recent wallet transactions</h2>
                <p className="mt-1 text-xs text-slate-400">Latest activity returned by Wallet Service</p>
              </div>
              <span className="text-xs text-slate-500">{totalElements} total</span>
            </div>

            {transactions.length === 0 ? (
              <div className="py-12 text-center text-sm text-slate-400">
                <Clock3 size={22} className="mx-auto mb-3 text-slate-500" />
                No wallet transactions yet.
              </div>
            ) : (
              <div className="mt-5 divide-y divide-white/[0.06]">
                {transactions.map((transaction) => {
                  const isCredit = transaction.type.toUpperCase() === 'CREDIT'
                  return (
                    <div key={transaction.id} className="flex items-center justify-between gap-4 py-4">
                      <div className="flex min-w-0 items-center gap-3">
                        <div className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl ${isCredit ? 'bg-emerald-500/10 text-emerald-400' : 'bg-rose-500/10 text-rose-400'}`}>
                          {isCredit ? <ArrowDownLeft size={19} /> : <ArrowUpRight size={19} />}
                        </div>
                        <div className="min-w-0">
                          <p className="truncate text-sm font-medium">{transaction.description || transaction.type}</p>
                          <p className="mt-1 text-xs text-slate-400">{transaction.type} · {formatDate(transaction.createdAt)}</p>
                          <p className="mt-1 text-[11px] text-slate-500">Status: {transaction.status}</p>
                        </div>
                      </div>
                      <div className="shrink-0 text-right">
                        <p className={`text-sm font-semibold ${isCredit ? 'text-emerald-400' : 'text-rose-300'}`}>
                          {isCredit ? '+' : '−'}{formatMoney(transaction.amount, wallet.currency)}
                        </p>
                        <p className="mt-1 text-[11px] text-slate-500">Balance {formatMoney(transaction.balanceAfter, wallet.currency)}</p>
                      </div>
                    </div>
                  )
                })}
              </div>
            )}

            {totalPages > 1 && (
              <div className="mt-5 flex flex-wrap items-center justify-between gap-3 border-t border-white/[0.06] pt-4">
                <p className="text-xs text-slate-400">Page {currentPage + 1} of {totalPages}</p>
                <div className="flex items-center gap-2">
                  <button type="button" onClick={() => void loadWallet(currentPage - 1)} disabled={isLoading || currentPage === 0} className="rounded-lg border border-white/10 px-3 py-2 text-xs font-medium text-slate-300 transition hover:bg-white/5 disabled:cursor-not-allowed disabled:opacity-40">Previous</button>
                  <button type="button" onClick={() => void loadWallet(currentPage + 1)} disabled={isLoading || currentPage >= totalPages - 1} className="rounded-lg border border-white/10 px-3 py-2 text-xs font-medium text-slate-300 transition hover:bg-white/5 disabled:cursor-not-allowed disabled:opacity-40">Next</button>
                </div>
              </div>
            )}
          </section>
        </>
      ) : null}
    </div>
  )
}

export default Wallets
