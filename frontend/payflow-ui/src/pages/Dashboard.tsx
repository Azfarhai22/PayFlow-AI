import { useCallback, useEffect, useState } from 'react'
import axios from 'axios'
import { Link } from 'react-router-dom'
import {
  ArrowDownLeft,
  ArrowUpRight,
  ArrowRight,
  Wallet,
  ShieldCheck,
  MoreHorizontal,
  RefreshCw,
  CircleAlert,
  Clock3,
} from 'lucide-react'

import {
  AreaChart,
  Area,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
} from 'recharts'
import apiClient from '../lib/api'

interface WalletData {
  balance: number
  currency: string
}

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
}

const cashFlowData = [
  { month: 'Jul', income: 42000, expenses: 28000 },
  { month: 'Aug', income: 52000, expenses: 35000 },
  { month: 'Sep', income: 46000, expenses: 31000 },
  { month: 'Oct', income: 68000, expenses: 42000 },
  { month: 'Nov', income: 58000, expenses: 39000 },
  { month: 'Dec', income: 82000, expenses: 48000 },
]

function formatMoney(amount: number, currency = 'INR') {
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency,
    minimumFractionDigits: 2,
  }).format(amount)
}

function formatDate(value: string) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return 'Date unavailable'
  return new Intl.DateTimeFormat('en-IN', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date)
}

function getErrorMessage(error: unknown) {
  if (axios.isAxiosError(error)) {
    if (error.response?.status === 401) {
      return 'Your session has expired. Please log in again.'
    }
    return error.response?.data?.detail
      || error.response?.data?.message
      || 'Unable to load dashboard data. Please try again.'
  }
  return 'Something went wrong while loading dashboard data.'
}

function Dashboard() {
  const [wallet, setWallet] = useState<WalletData | null>(null)
  const [transactions, setTransactions] = useState<WalletTransaction[]>([])
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState('')
  const [walletMissing, setWalletMissing] = useState(false)

  const loadDashboard = useCallback(async () => {
    const [walletResult, transactionsResult] = await Promise.allSettled([
      apiClient.get<WalletData>('/v1/wallets/me'),
      apiClient.get<TransactionPage>('/v1/wallets/me/transactions?page=0&size=5'),
    ])

    setError('')
    setWalletMissing(false)

    if (walletResult.status === 'fulfilled') {
      setWallet(walletResult.value.data)
    } else {
      setWallet(null)
      if (
        axios.isAxiosError(walletResult.reason)
        && walletResult.reason.response?.status === 404
      ) {
        setWalletMissing(true)
      } else {
        setError(getErrorMessage(walletResult.reason))
      }
    }

    if (transactionsResult.status === 'fulfilled') {
      setTransactions(transactionsResult.value.data.content ?? [])
    } else {
      setTransactions([])
      if (
        !(
          axios.isAxiosError(transactionsResult.reason)
          && transactionsResult.reason.response?.status === 404
        )
      ) {
        setError((current) => current || getErrorMessage(transactionsResult.reason))
      }
    }

    setIsLoading(false)
  }, [])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadDashboard()
    }, 0)

    return () => window.clearTimeout(timer)
  }, [loadDashboard])

  const today = new Intl.DateTimeFormat('en-IN', {
    weekday: 'long',
    month: 'long',
    day: 'numeric',
    year: 'numeric',
  }).format(new Date())

  return (
    <div className="mx-auto max-w-[1500px] space-y-7">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-sm text-slate-400">{today}</p>
          <h1 className="mt-1 text-2xl font-semibold tracking-tight sm:text-3xl">
            Your financial overview
          </h1>
          <p className="mt-2 text-sm text-slate-400">
            Here's what's happening with your money.
          </p>
        </div>

        <button
          type="button"
          onClick={() => void loadDashboard()}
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

      <section className="grid gap-4 sm:grid-cols-2">
        <div className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-5 sm:col-span-2">
          <div className="flex items-center justify-between">
            <p className="text-sm text-slate-400">Available wallet balance</p>
            <div className="rounded-xl bg-violet-500/15 p-2 text-violet-300">
              <Wallet size={19} />
            </div>
          </div>

          <h2 className="mt-5 text-3xl font-semibold tracking-tight sm:text-4xl">
            {isLoading
              ? 'Loading…'
              : wallet
                ? formatMoney(wallet.balance, wallet.currency)
                : walletMissing
                  ? 'No wallet yet'
                  : '—'}
          </h2>

          <div className="mt-5 text-xs text-slate-400">
            {wallet
              ? 'Live balance from Wallet Service'
              : walletMissing
                ? 'Create a wallet to start using PayFlow AI.'
                : 'Balance is retrieved from your authenticated wallet.'}
          </div>

          {walletMissing && (
            <Link
              to="/wallets"
              className="mt-4 inline-flex items-center gap-2 text-sm font-medium text-violet-300 hover:text-violet-200"
            >
              Create your wallet <ArrowRight size={16} />
            </Link>
          )}
        </div>
      </section>

      <section className="grid gap-5 xl:grid-cols-3">
        <div className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-5 xl:col-span-2 sm:p-6">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h3 className="font-semibold">Cash flow</h3>
              <p className="mt-1 text-xs text-slate-400">
                Sample data · Not connected to live transactions
              </p>
            </div>
            <div className="flex gap-4 text-xs">
              <span className="flex items-center gap-2 text-slate-300">
                <span className="h-2 w-2 rounded-full bg-violet-400" />
                Income
              </span>
              <span className="flex items-center gap-2 text-slate-300">
                <span className="h-2 w-2 rounded-full bg-cyan-400" />
                Expenses
              </span>
            </div>
          </div>

          <div className="mt-6 h-[260px] w-full">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={cashFlowData}>
                <defs>
                  <linearGradient id="incomeGradient" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stopColor="#8B5CF6" stopOpacity={0.3} />
                    <stop offset="95%" stopColor="#8B5CF6" stopOpacity={0} />
                  </linearGradient>
                  <linearGradient id="expenseGradient" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stopColor="#22D3EE" stopOpacity={0.2} />
                    <stop offset="95%" stopColor="#22D3EE" stopOpacity={0} />
                  </linearGradient>
                </defs>
                <CartesianGrid stroke="#26334D" strokeDasharray="3 3" vertical={false} />
                <XAxis dataKey="month" stroke="#8491A8" tickLine={false} axisLine={false} />
                <YAxis
                  stroke="#8491A8"
                  tickLine={false}
                  axisLine={false}
                  tickFormatter={(value) => `₹${value / 1000}k`}
                  width={48}
                />
                <Tooltip
                  contentStyle={{
                    backgroundColor: '#101A33',
                    border: '1px solid #334155',
                    borderRadius: '12px',
                    color: '#fff',
                  }}
                  formatter={(value) => [`₹${Number(value).toLocaleString('en-IN')}`]}
                />
                <Area type="monotone" dataKey="income" stroke="#A78BFA" strokeWidth={2} fill="url(#incomeGradient)" />
                <Area type="monotone" dataKey="expenses" stroke="#22D3EE" strokeWidth={2} fill="url(#expenseGradient)" />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-5 sm:p-6">
          <div className="flex items-center justify-between">
            <h3 className="font-semibold">Risk overview</h3>
            <ShieldCheck className="text-emerald-400" size={20} />
          </div>
          <div className="mt-7 flex items-center justify-center">
            <div className="flex h-36 w-36 flex-col items-center justify-center rounded-full border-[9px] border-emerald-400/20">
              <span className="text-4xl font-semibold">—</span>
              <span className="mt-1 text-xs text-slate-400">Risk score</span>
            </div>
          </div>
          <p className="mt-6 text-center font-medium text-slate-300">Not available</p>
          <p className="mt-2 text-center text-xs leading-5 text-slate-400">
            Live risk analysis is not connected yet.
          </p>
        </div>
      </section>

      <section className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-5 sm:p-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="font-semibold">Recent transactions</h3>
            <p className="mt-1 text-xs text-slate-400">
              Latest activity from your Wallet Service
            </p>
          </div>
          <div className="flex items-center gap-4">
            <Link to="/wallets" className="flex items-center gap-2 text-sm text-violet-300 hover:text-violet-200">
              View wallet <ArrowRight size={16} />
            </Link>
            <Link to="/transactions" className="flex items-center gap-2 text-sm text-violet-300 hover:text-violet-200">
              Full history <ArrowRight size={16} />
            </Link>
          </div>
        </div>

        {isLoading ? (
          <p className="py-10 text-center text-sm text-slate-400">Loading transactions…</p>
        ) : transactions.length === 0 ? (
          <div className="py-10 text-center text-sm text-slate-400">
            <Clock3 size={22} className="mx-auto mb-3 text-slate-500" />
            No wallet transactions yet.
          </div>
        ) : (
          <div className="mt-5 divide-y divide-white/[0.06]">
            {transactions.map((transaction) => {
              const isCredit = transaction.type.toUpperCase() === 'CREDIT'
              return (
                <div key={transaction.id} className="flex items-center justify-between gap-3 py-4">
                  <div className="flex min-w-0 items-center gap-3">
                    <div className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl ${isCredit ? 'bg-emerald-500/10 text-emerald-400' : 'bg-rose-500/10 text-rose-400'}`}>
                      {isCredit ? <ArrowDownLeft size={19} /> : <ArrowUpRight size={19} />}
                    </div>
                    <div className="min-w-0">
                      <p className="truncate text-sm font-medium">
                        {transaction.description || transaction.type}
                      </p>
                      <p className="mt-1 text-xs text-slate-400">
                        {transaction.type} · {formatDate(transaction.createdAt)}
                      </p>
                      <p className="mt-1 text-[11px] text-slate-500">
                        Status: {transaction.status}
                      </p>
                    </div>
                  </div>
                  <p className={`shrink-0 text-sm font-semibold ${isCredit ? 'text-emerald-400' : 'text-rose-300'}`}>
                    {isCredit ? '+' : '−'}{wallet
                      ? formatMoney(transaction.amount, wallet.currency)
                      : formatMoney(transaction.amount)}
                  </p>
                </div>
              )
            })}
          </div>
        )}
      </section>

      <p className="pb-2 text-center text-xs text-slate-500">
        <MoreHorizontal className="mr-1 inline" size={14} />
        PayFlow AI · Wallet balance and transactions are live; chart is sample data.
      </p>
    </div>
  )
}

export default Dashboard
