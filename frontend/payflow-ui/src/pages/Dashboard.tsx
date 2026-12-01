
import {
  ArrowDownLeft,
  ArrowUpRight,
  ArrowRight,
  Wallet,
  TrendingUp,
  TrendingDown,
  ShieldCheck,
  MoreHorizontal,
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

const cashFlowData = [
  { month: 'Jul', income: 42000, expenses: 28000 },
  { month: 'Aug', income: 52000, expenses: 35000 },
  { month: 'Sep', income: 46000, expenses: 31000 },
  { month: 'Oct', income: 68000, expenses: 42000 },
  { month: 'Nov', income: 58000, expenses: 39000 },
  { month: 'Dec', income: 82000, expenses: 48000 },
]

const transactions = [
  {
    name: 'Salary Credit',
    category: 'Income',
    date: 'Today, 9:41 AM',
    amount: '+₹85,000',
    type: 'income',
    initials: 'SC',
  },
  {
    name: 'Amazon India',
    category: 'Shopping',
    date: 'Today, 8:20 AM',
    amount: '-₹2,499',
    type: 'expense',
    initials: 'A',
  },
  {
    name: 'Swiggy',
    category: 'Food & Dining',
    date: 'Yesterday, 7:15 PM',
    amount: '-₹640',
    type: 'expense',
    initials: 'S',
  },
  {
    name: 'Freelance Payment',
    category: 'Income',
    date: 'Yesterday, 11:30 AM',
    amount: '+₹12,500',
    type: 'income',
    initials: 'FP',
  },
]

function Dashboard() {
  return (
    <div className="mx-auto max-w-[1500px] space-y-7">

      {/* Page heading */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-sm text-slate-400">
            Monday, December 1, 2026
          </p>

          <h1 className="mt-1 text-2xl font-semibold tracking-tight sm:text-3xl">
            Your financial overview
          </h1>

          <p className="mt-2 text-sm text-slate-400">
            Here's what's happening with your money.
          </p>
        </div>

        <div className="flex items-center gap-2 rounded-full border border-amber-400/20 bg-amber-400/10 px-3 py-2 text-xs font-medium text-amber-300">
          <span className="h-2 w-2 rounded-full bg-amber-400" />
          Simulation Mode
        </div>
      </div>

      {/* Balance cards */}
      <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">

        <div className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-5 sm:col-span-2">
          <div className="flex items-center justify-between">
            <p className="text-sm text-slate-400">Total balance</p>

            <div className="rounded-xl bg-violet-500/15 p-2 text-violet-300">
              <Wallet size={19} />
            </div>
          </div>

          <h2 className="mt-5 text-3xl font-semibold tracking-tight sm:text-4xl">
            ₹4,28,650<span className="text-violet-300">.00</span>
          </h2>

          <div className="mt-5 flex items-center gap-2 text-xs text-slate-400">
            <span className="flex items-center gap-1 text-emerald-400">
              <TrendingUp size={14} /> 8.2%
            </span>
            compared with last month
          </div>
        </div>

        <div className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-5">
          <div className="flex items-center justify-between">
            <p className="text-sm text-slate-400">Total income</p>

            <div className="rounded-xl bg-emerald-500/15 p-2 text-emerald-400">
              <ArrowDownLeft size={19} />
            </div>
          </div>

          <h2 className="mt-5 text-2xl font-semibold">₹1,84,200</h2>

          <p className="mt-5 flex items-center gap-1 text-xs text-emerald-400">
            <TrendingUp size={14} /> 12.5% this month
          </p>
        </div>

        <div className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-5">
          <div className="flex items-center justify-between">
            <p className="text-sm text-slate-400">Total expenses</p>

            <div className="rounded-xl bg-rose-500/15 p-2 text-rose-400">
              <ArrowUpRight size={19} />
            </div>
          </div>

          <h2 className="mt-5 text-2xl font-semibold">₹96,430</h2>

          <p className="mt-5 flex items-center gap-1 text-xs text-rose-400">
            <TrendingDown size={14} /> 4.3% this month
          </p>
        </div>
      </section>

      {/* Cash flow and risk overview */}
      <section className="grid gap-5 xl:grid-cols-3">

        <div className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-5 xl:col-span-2 sm:p-6">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h3 className="font-semibold">Cash flow</h3>
              <p className="mt-1 text-xs text-slate-400">
                Income vs expenses · Last 6 months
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
                  <linearGradient
                    id="incomeGradient"
                    x1="0"
                    y1="0"
                    x2="0"
                    y2="1"
                  >
                    <stop offset="0%" stopColor="#8B5CF6" stopOpacity={0.3} />
                    <stop offset="95%" stopColor="#8B5CF6" stopOpacity={0} />
                  </linearGradient>

                  <linearGradient
                    id="expenseGradient"
                    x1="0"
                    y1="0"
                    x2="0"
                    y2="1"
                  >
                    <stop offset="0%" stopColor="#22D3EE" stopOpacity={0.2} />
                    <stop offset="95%" stopColor="#22D3EE" stopOpacity={0} />
                  </linearGradient>
                </defs>

                <CartesianGrid
                  stroke="#26334D"
                  strokeDasharray="3 3"
                  vertical={false}
                />

                <XAxis
                  dataKey="month"
                  stroke="#8491A8"
                  tickLine={false}
                  axisLine={false}
                />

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
                  formatter={(value) => [
                    `₹${Number(value).toLocaleString('en-IN')}`,
                  ]}
                />

                <Area
                  type="monotone"
                  dataKey="income"
                  stroke="#A78BFA"
                  strokeWidth={2}
                  fill="url(#incomeGradient)"
                />

                <Area
                  type="monotone"
                  dataKey="expenses"
                  stroke="#22D3EE"
                  strokeWidth={2}
                  fill="url(#expenseGradient)"
                />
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
              <span className="text-4xl font-semibold">92</span>
              <span className="mt-1 text-xs text-slate-400">
                Risk score
              </span>
            </div>
          </div>

          <p className="mt-6 text-center font-medium text-emerald-400">
            Low Risk
          </p>

          <p className="mt-2 text-center text-xs leading-5 text-slate-400">
            Demo rule-based assessment. Not a live AI prediction.
          </p>

          <div className="mt-6 rounded-xl bg-white/[0.04] p-3 text-xs text-slate-400">
            <div className="flex justify-between">
              <span>Transactions monitored</span>
              <span className="text-white">128</span>
            </div>

            <div className="mt-3 flex justify-between">
              <span>Flagged in simulation</span>
              <span className="text-amber-300">03</span>
            </div>
          </div>
        </div>
      </section>

      {/* Recent transactions */}
      <section className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-5 sm:p-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="font-semibold">Recent transactions</h3>
            <p className="mt-1 text-xs text-slate-400">
              Your latest account activity
            </p>
          </div>

          <button className="flex items-center gap-2 text-sm text-violet-300 hover:text-violet-200">
            View all <ArrowRight size={16} />
          </button>
        </div>

        <div className="mt-5 divide-y divide-white/[0.06]">
          {transactions.map((transaction) => (
            <div
              key={transaction.name}
              className="flex items-center justify-between gap-3 py-4"
            >
              <div className="flex min-w-0 items-center gap-3">
                <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-white/[0.06] text-sm font-semibold text-slate-300">
                  {transaction.initials}
                </div>

                <div className="min-w-0">
                  <p className="truncate text-sm font-medium">
                    {transaction.name}
                  </p>

                  <p className="mt-1 text-xs text-slate-400">
                    {transaction.category} · {transaction.date}
                  </p>
                </div>
              </div>

              <p
                className={`shrink-0 text-sm font-semibold ${
                  transaction.type === 'income'
                    ? 'text-emerald-400'
                    : 'text-white'
                }`}
              >
                {transaction.amount}
              </p>
            </div>
          ))}
        </div>
      </section>

      <p className="pb-2 text-center text-xs text-slate-500">
        <MoreHorizontal className="mr-1 inline" size={14} />
        PayFlow AI · Demo financial data
      </p>
    </div>
  )
}

export default Dashboard
