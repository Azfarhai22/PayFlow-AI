
import { useState } from 'react'
import { Link } from 'react-router-dom'
import {
  ArrowRight,
  ArrowUpRight,
  Bell,
  BrainCircuit,
  CheckCircle2,
  CreditCard,
  Eye,
  History,
  LockKeyhole,
  Menu,
  ScanLine,
  ShieldCheck,
  TrendingUp,
  Wallet,
  X,
  Zap,
  Fingerprint,
  Server,
  Activity,
} from 'lucide-react'

type PhoneVariant = 'history' | 'wallet' | 'risk' | 'insights'

function TransactionRow({
  name,
  amount,
  positive = false,
}: {
  name: string
  amount: string
  positive?: boolean
}) {
  return (
    <div className="mt-3 flex items-center justify-between gap-2">
      <div className="flex min-w-0 items-center gap-2">
        <div className="h-7 w-7 shrink-0 rounded-lg border border-white/10 bg-white/5" />
        <span className="truncate text-[9px] text-slate-300">{name}</span>
      </div>
      <span className={`shrink-0 text-[9px] font-semibold ${positive ? 'text-emerald-400' : 'text-white'}`}>
        {amount}
      </span>
    </div>
  )
}

function PhonePreview({ variant }: { variant: PhoneVariant }) {
  const titles = {
    history: 'Activity',
    wallet: 'My Wallet',
    risk: 'Risk Lens',
    insights: 'Insights',
  }

  return (
    <div
      className={`relative h-[310px] w-[165px] shrink-0 overflow-hidden rounded-[29px] border border-white/20 bg-[#090b19] p-[6px] shadow-[0_25px_70px_rgba(0,0,0,0.65)] sm:h-[370px] sm:w-[195px] ${
        variant === 'wallet'
          ? 'z-30 -translate-y-3 scale-110 border-violet-300/40'
          : 'z-10'
      }`}
    >
      <div className="relative h-full overflow-hidden rounded-[23px] bg-gradient-to-b from-[#19132e] via-[#0c1021] to-[#080b17]">
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,#7136a944,transparent_60%)]" />

        <div className="relative px-3 pt-3">
          <div className="mb-4 flex items-center justify-between px-1 text-[8px] text-slate-300">
            <span>9:41</span>
            <div className="h-3.5 w-14 rounded-full bg-black" />
            <span>● ▰</span>
          </div>

          <div className="flex items-center justify-between">
            <div>
              <p className="text-[8px] text-slate-400">
                {variant === 'wallet' ? 'Welcome back, Azfar' : 'Your financial overview'}
              </p>
              <h3 className="mt-1 text-sm font-bold text-white">{titles[variant]}</h3>
            </div>
            <div className="grid h-7 w-7 place-items-center rounded-full border border-white/10 bg-white/5 text-violet-200">
              <Bell size={13} />
            </div>
          </div>

          {variant === 'wallet' && (
            <>
              <div className="mt-5 rounded-2xl border border-violet-300/20 bg-gradient-to-br from-[#6636a5] via-[#39316f] to-[#153b68] p-3.5 shadow-xl">
                <div className="flex items-center justify-between text-[8px] text-violet-100/80">
                  <span>Total balance</span>
                  <Eye size={12} />
                </div>
                <p className="mt-3 text-xl font-bold text-white">₹4,28,650</p>
                <div className="mt-4 flex items-center justify-between text-[8px] text-violet-100/70">
                  <span>PAYFLOW · DEMO</span>
                  <CreditCard size={16} />
                </div>
              </div>

              <div className="mt-4 grid grid-cols-3 gap-2">
                {[Wallet, ArrowRight, ScanLine].map((Icon, index) => (
                  <div key={index} className="text-center">
                    <div className="mx-auto grid h-8 w-8 place-items-center rounded-xl border border-white/10 bg-white/5 text-violet-200">
                      <Icon size={14} />
                    </div>
                    <p className="mt-1 text-[8px] text-slate-400">
                      {['Add', 'Send', 'Scan'][index]}
                    </p>
                  </div>
                ))}
              </div>

              <p className="mt-5 text-[9px] font-semibold text-white">Recent activity</p>
              <TransactionRow name="Coffee House" amount="-₹350" />
              <TransactionRow name="Salary credit" amount="+₹45,000" positive />
              <TransactionRow name="Shopping" amount="-₹2,499" />
            </>
          )}

          {variant === 'history' && (
            <>
              <div className="mt-5 rounded-xl border border-white/10 bg-white/[0.04] p-3">
                <p className="text-[8px] text-slate-400">This month</p>
                <p className="mt-2 text-lg font-bold text-white">₹96,430</p>
                <p className="mt-1 text-[8px] text-slate-500">Total spending · Demo</p>
              </div>
              <p className="mt-5 text-[9px] font-semibold text-white">Transactions</p>
              <TransactionRow name="Online payment" amount="-₹1,299" />
              <TransactionRow name="Salary credit" amount="+₹85,000" positive />
              <TransactionRow name="Food & dining" amount="-₹640" />
              <TransactionRow name="Shopping" amount="-₹2,499" />
            </>
          )}

          {variant === 'risk' && (
            <>
              <div className="mt-6 rounded-2xl border border-emerald-400/20 bg-emerald-400/[0.06] p-3 text-center">
                <div className="mx-auto grid h-16 w-16 place-items-center rounded-full border-[5px] border-emerald-400/40">
                  <span className="text-xl font-bold text-white">92</span>
                </div>
                <p className="mt-2 text-xs font-semibold text-emerald-300">Low Risk</p>
                <p className="mt-1 text-[8px] text-slate-400">Illustrative demo score</p>
              </div>
              <p className="mt-5 text-[9px] font-semibold text-white">Risk indicators</p>
              {['Transaction pattern', 'Amount variation', 'Activity history'].map((item, index) => (
                <div key={item} className="mt-3">
                  <div className="flex justify-between text-[8px]">
                    <span className="text-slate-400">{item}</span>
                    <span className="text-emerald-300">{[92, 86, 95][index]}%</span>
                  </div>
                  <div className="mt-1.5 h-1 rounded-full bg-white/10">
                    <div
                      className="h-full rounded-full bg-gradient-to-r from-violet-500 to-emerald-400"
                      style={{ width: `${[92, 86, 95][index]}%` }}
                    />
                  </div>
                </div>
              ))}
              <p className="mt-4 text-[8px] leading-4 text-slate-500">
                Simulated rule-based assessment. Not a live AI prediction.
              </p>
            </>
          )}

          {variant === 'insights' && (
            <>
              <div className="mt-5 rounded-xl border border-white/10 bg-white/[0.04] p-3">
                <p className="text-[8px] text-slate-400">Monthly income</p>
                <p className="mt-2 text-lg font-bold text-white">₹1,84,200</p>
                <p className="mt-1 text-[8px] text-emerald-400">↑ 12.5% this month</p>
              </div>
              <p className="mt-5 text-[9px] font-semibold text-white">Spending overview</p>
              {['Shopping', 'Food', 'Travel', 'Bills'].map((item, index) => (
                <div key={item} className="mt-3">
                  <div className="flex justify-between text-[8px]">
                    <span className="text-slate-400">{item}</span>
                    <span className="text-white">{['35%', '25%', '20%', '20%'][index]}</span>
                  </div>
                  <div className="mt-1.5 h-1 rounded-full bg-white/10">
                    <div
                      className="h-full rounded-full bg-gradient-to-r from-violet-500 to-cyan-400"
                      style={{ width: ['35%', '25%', '20%', '20%'][index] }}
                    />
                  </div>
                </div>
              ))}
            </>
          )}

          <div className="absolute bottom-2 left-2 right-2 flex justify-around border-t border-white/10 pt-2 text-slate-500">
            <Wallet size={13} />
            <History size={13} />
            <BrainCircuit size={13} />
            <ShieldCheck size={13} />
          </div>
        </div>
      </div>
    </div>
  )
}

const features = [
  {
    icon: Wallet,
    title: 'Smart Wallets',
    description: 'Manage multiple wallets and keep your money organized in one place.',
  },
  {
    icon: ShieldCheck,
    title: 'Secure Transactions',
    description: 'Explore a backend architecture designed around secure transaction processing.',
  },
  {
    icon: BrainCircuit,
    title: 'AI Risk Lens',
    description: 'Understand transaction risk through explainable demonstration analysis.',
  },
  {
    icon: TrendingUp,
    title: 'Financial Insights',
    description: 'Explore spending patterns and financial activity through visual analytics.',
  },
]

function Landing() {
  const [menuOpen, setMenuOpen] = useState(false)
  const [demoOpen, setDemoOpen] = useState(false)

  const demoMessage = (
    <div
      className={`absolute right-0 top-full mt-3 w-[320px] max-w-[calc(100vw-2rem)] origin-top-right rounded-2xl border border-amber-300/20 bg-[#111023]/95 p-4 text-left shadow-[0_15px_50px_rgba(0,0,0,0.5)] backdrop-blur-2xl transition-all duration-300 ${
        demoOpen
          ? 'visible translate-y-0 scale-100 opacity-100'
          : 'invisible -translate-y-2 scale-95 opacity-0'
      }`}
    >
      <div className="flex items-center gap-2">
        <ShieldCheck size={17} className="text-amber-300" />
        <p className="text-sm font-semibold text-amber-200">
          Demo Environment
        </p>
      </div>

      <p className="mt-3 text-xs leading-6 text-slate-300">
        PayFlow AI is an educational fintech demonstration.
        Wallet balances, transactions and risk indicators are simulated.
        No real payments or banking transactions are processed.
      </p>

      <div className="mt-3 flex items-center gap-2 border-t border-white/10 pt-3">
        <CheckCircle2 size={14} className="text-emerald-400" />
        <span className="text-[10px] text-slate-400">
          Safe to explore · Simulated data only
        </span>
      </div>
    </div>
  )

  const demoBadge = (
    <>
      <div className="flex items-center gap-3 rounded-2xl border border-amber-300/20 bg-[#171326]/75 px-4 py-3 text-left shadow-[0_8px_35px_rgba(0,0,0,0.25)] backdrop-blur-xl transition duration-300 hover:border-amber-300/40 hover:bg-[#211a35] hover:shadow-[0_0_30px_rgba(251,191,36,0.10)]">
        <div className="grid h-9 w-9 shrink-0 place-items-center rounded-xl border border-amber-300/15 bg-amber-300/10 text-amber-300">
          <Activity size={19} />
        </div>

        <div>
          <p className="text-xs font-semibold text-amber-200">
            Demo Environment
          </p>
          <p className="mt-1 text-[10px] text-slate-300">
            No real money involved
          </p>
        </div>

        <span className="ml-1 rounded-full border border-emerald-400/20 bg-emerald-400/10 px-2 py-1 text-[8px] font-bold tracking-wider text-emerald-300">
          DEMO
        </span>
      </div>
      {demoMessage}
    </>
  )

  return (
    <main className="min-h-screen overflow-hidden bg-[#080611] text-white selection:bg-violet-500/30">
      {/* Aurora background */}
      <div className="pointer-events-none fixed inset-0 overflow-hidden">
        <div className="absolute -top-32 left-1/2 h-[600px] w-[900px] -translate-x-1/2 rounded-full bg-purple-700/20 blur-[160px]" />
        <div className="absolute left-1/2 top-[250px] h-[550px] w-[700px] -translate-x-1/2 bg-fuchsia-600/15 blur-[150px]" />
        <div className="absolute bottom-0 left-1/2 h-[500px] w-[900px] -translate-x-1/2 rounded-full bg-violet-500/20 blur-[150px]" />
      </div>

      {/* Navbar */}
      <header className="relative z-50 px-5 pt-4 sm:px-8">
        <nav className="mx-auto flex max-w-7xl items-center justify-between rounded-2xl border border-white/[0.09] bg-white/[0.035] px-5 py-3 backdrop-blur-xl sm:px-7">
          <Link to="/" className="flex items-center gap-3">
            <div className="grid h-10 w-10 place-items-center rounded-xl bg-gradient-to-br from-violet-500 via-purple-500 to-cyan-400 shadow-lg shadow-violet-500/20">
              <Zap size={21} fill="white" />
            </div>
            <span className="text-xl font-bold tracking-tight">
              PayFlow <span className="text-violet-400">AI</span>
            </span>
          </Link>

          <div className="hidden items-center gap-9 text-sm text-slate-400 md:flex">
            <a href="#features" className="transition hover:text-white">Features</a>
            <a href="#how-it-works" className="transition hover:text-white">How It Works</a>
            <a href="#security" className="transition hover:text-white">Security</a>
          </div>

          <div className="hidden items-center sm:flex">
            <Link to="/login" className="text-sm text-slate-300 transition hover:text-white">
              Login
            </Link>
          </div>

          <button
            type="button"
            onClick={() => setMenuOpen(!menuOpen)}
            className="rounded-xl border border-white/10 bg-white/5 p-2.5 sm:hidden"
            aria-label="Toggle navigation"
          >
            {menuOpen ? <X size={21} /> : <Menu size={21} />}
          </button>
        </nav>

        {menuOpen && (
          <div className="absolute left-5 right-5 top-20 z-50 rounded-2xl border border-white/10 bg-[#111023]/95 p-5 shadow-2xl backdrop-blur-xl sm:hidden">
            <div className="flex flex-col gap-5 text-sm text-slate-300">
              <a href="#features" onClick={() => setMenuOpen(false)}>Features</a>
              <a href="#how-it-works" onClick={() => setMenuOpen(false)}>How It Works</a>
              <a href="#security" onClick={() => setMenuOpen(false)}>Security</a>
              <Link to="/login" onClick={() => setMenuOpen(false)}>Login</Link>
            </div>
          </div>
        )}
      </header>

      {/* Hero */}
      <section className="relative px-4 pt-10 text-center sm:px-6 sm:pt-12 lg:pt-14">

        {/* Desktop interactive Demo badge */}
        <div
          className="absolute right-4 top-3 z-40 hidden sm:block md:right-[7%] md:top-5"
          onMouseEnter={() => setDemoOpen(true)}
          onMouseLeave={() => setDemoOpen(false)}
        >
          <button
            type="button"
            onClick={() => setDemoOpen((previous) => !previous)}
            onFocus={() => setDemoOpen(true)}
            aria-expanded={demoOpen}
            aria-label="Show demo environment information"
            className="rounded-2xl text-left focus-visible:outline-2 focus-visible:outline-amber-300"
          >
            {demoBadge}
          </button>
        </div>

        {/* Mobile interactive Demo badge */}
        <div className="relative z-40 mb-5 flex justify-center sm:hidden">
          <div className="relative">
            <button
              type="button"
              onClick={() => setDemoOpen((previous) => !previous)}
              aria-expanded={demoOpen}
              aria-label="Show demo environment information"
              className="rounded-2xl text-left focus-visible:outline-2 focus-visible:outline-amber-300"
            >
              {demoBadge}
            </button>
          </div>
        </div>

        <div className="mx-auto inline-flex items-center gap-2 rounded-full border border-violet-300/25 bg-violet-400/[0.08] px-4 py-2 text-xs font-medium text-violet-200">
          <Zap size={13} className="text-violet-300" />
          Intelligent Payment & Financial Platform
        </div>

        <h1 className="mx-auto mt-5 max-w-4xl text-[40px] font-bold leading-[1.1] tracking-[-0.045em] sm:text-6xl lg:text-[72px]">
          Your Money.
          <span className="block bg-gradient-to-r from-violet-300 via-fuchsia-300 to-cyan-300 bg-clip-text text-transparent">
            Your Intelligence.
          </span>
        </h1>

        <p className="mx-auto mt-4 max-w-2xl text-sm leading-7 text-slate-400 sm:text-base sm:leading-8">
          Send, manage and understand your money through an intelligent digital wallet experience.
          Explore secure payment management, transaction monitoring and financial insights — all in one place.
        </p>

        <div className="mt-6 flex flex-wrap justify-center gap-3">
          <Link
            to="/register"
            className="group flex items-center gap-2 rounded-xl bg-gradient-to-r from-violet-600 to-purple-600 px-7 py-3.5 text-sm font-semibold shadow-[0_10px_35px_rgba(139,92,246,0.3)] transition hover:-translate-y-1"
          >
            Get Started <ArrowRight size={16} className="transition group-hover:translate-x-1" />
          </Link>
          <a
            href="#features"
            className="flex items-center gap-2 rounded-xl border border-white/15 bg-white/[0.04] px-7 py-3.5 text-sm font-semibold text-slate-200 transition hover:border-violet-300/40 hover:bg-white/[0.08]"
          >
            Explore Features <ArrowUpRight size={16} />
          </a>
        </div>

        {/* Phone mockups */}
        <div className="relative mx-auto mt-7 max-w-6xl sm:mt-9">
          <div className="pointer-events-none absolute left-1/2 top-16 h-64 w-[80%] -translate-x-1/2 rounded-full bg-fuchsia-500/25 blur-[100px]" />
          <div className="pointer-events-none absolute left-1/2 top-24 h-64 w-[60%] -translate-x-1/2 rounded-full bg-violet-500/30 blur-[100px]" />
          <div className="pointer-events-none absolute inset-x-[10%] top-0 h-full bg-[repeating-linear-gradient(90deg,transparent_0px,transparent_36px,rgba(170,120,255,0.035)_37px,transparent_65px)]" />

          <div className="relative flex items-end justify-center overflow-hidden px-1 pb-5 pt-4 sm:gap-0 sm:overflow-visible sm:px-4">
            <div className="hidden -mr-9 sm:block">
              <div className="origin-bottom-right -rotate-[12deg] transition duration-700 hover:-translate-y-3 hover:-rotate-6">
                <PhonePreview variant="history" />
              </div>
            </div>

            <div className="hidden -mr-8 translate-y-2 sm:block">
              <div className="origin-bottom-right -rotate-[6deg] transition duration-700 hover:-translate-y-3 hover:rotate-0">
                <PhonePreview variant="insights" />
              </div>
            </div>

            <div className="relative z-30 -mr-5 sm:-mr-8">
              <PhonePreview variant="wallet" />
            </div>

            <div className="relative z-20 -ml-5 sm:-ml-8">
              <div className="origin-bottom-left rotate-[8deg] transition duration-700 hover:-translate-y-3 hover:rotate-2">
                <PhonePreview variant="risk" />
              </div>
            </div>
          </div>

          <p className="relative mt-2 text-[10px] tracking-wide text-slate-500 sm:text-xs">
            Illustrative product previews · No real financial data
          </p>
        </div>
      </section>

      {/* Features */}
      <section id="features" className="relative border-y border-white/[0.07] bg-white/[0.025] px-6 py-20 sm:px-8">
        <div className="mx-auto max-w-7xl">
          <div className="mx-auto max-w-2xl text-center">
            <p className="text-xs font-semibold uppercase tracking-[0.25em] text-violet-300">
              One connected experience
            </p>
            <h2 className="mt-5 text-3xl font-bold tracking-tight sm:text-5xl">
              Everything your money needs.
            </h2>
            <p className="mt-5 text-sm leading-7 text-slate-400 sm:text-base">
              Explore the tools that bring wallet management, payment activity and financial intelligence together.
            </p>
          </div>

          <div className="mt-14 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
            {features.map(({ icon: Icon, title, description }) => (
              <article
                key={title}
                className="group rounded-2xl border border-white/[0.08] bg-[#111023]/80 p-6 transition duration-300 hover:-translate-y-2 hover:border-violet-400/30 hover:bg-violet-500/[0.06]"
              >
                <div className="mb-7 grid h-12 w-12 place-items-center rounded-xl border border-violet-300/15 bg-violet-400/10 text-violet-300">
                  <Icon size={23} />
                </div>
                <h3 className="font-semibold text-white">{title}</h3>
                <p className="mt-3 text-sm leading-7 text-slate-400">{description}</p>
              </article>
            ))}
          </div>
        </div>
      </section>

      {/* How it works */}
      <section id="how-it-works" className="relative px-6 py-24 sm:px-8">
        <div className="mx-auto max-w-7xl">
          <div className="text-center">
            <p className="text-xs font-semibold uppercase tracking-[0.25em] text-cyan-300">How it works</p>
            <h2 className="mt-5 text-3xl font-bold sm:text-5xl">A smarter financial journey.</h2>
          </div>

          <div className="mt-14 grid gap-6 md:grid-cols-3">
            {[
              { number: '01', icon: Wallet, title: 'Create your wallet', text: 'Explore an organized digital wallet experience.' },
              { number: '02', icon: CreditCard, title: 'Manage transactions', text: 'Try simulated transfers and view transaction activity.' },
              { number: '03', icon: BrainCircuit, title: 'Explore insights', text: 'Understand spending patterns and illustrative risk indicators.' },
            ].map(({ number, icon: Icon, title, text }) => (
              <div key={number} className="rounded-2xl border border-white/[0.08] bg-white/[0.025] p-7">
                <div className="flex items-center justify-between">
                  <div className="grid h-12 w-12 place-items-center rounded-xl bg-violet-500/10 text-violet-300">
                    <Icon size={23} />
                  </div>
                  <span className="text-3xl font-bold text-white/10">{number}</span>
                </div>
                <h3 className="mt-7 text-xl font-semibold">{title}</h3>
                <p className="mt-3 text-sm leading-7 text-slate-400">{text}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Security */}
      <section
        id="security"
        className="relative overflow-hidden px-6 pb-28 pt-12 sm:px-8"
      >
        <div className="pointer-events-none absolute -left-40 top-20 h-96 w-96 rounded-full bg-violet-600/15 blur-[130px]" />
        <div className="pointer-events-none absolute -right-40 bottom-10 h-96 w-96 rounded-full bg-cyan-500/10 blur-[130px]" />

        <div className="relative mx-auto max-w-7xl overflow-hidden rounded-[32px] border border-white/10 bg-gradient-to-br from-[#19152e] via-[#111529] to-[#0b192b] p-7 shadow-2xl shadow-purple-950/20 sm:p-12 lg:p-16">
          <div className="grid items-center gap-14 lg:grid-cols-[1fr_1.1fr]">
            <div>
              <div className="inline-flex items-center gap-2 rounded-full border border-cyan-400/20 bg-cyan-400/[0.08] px-4 py-2 text-xs font-semibold uppercase tracking-[0.18em] text-cyan-300">
                <ShieldCheck size={15} />
                Security by design
              </div>

              <h2 className="mt-7 text-4xl font-bold leading-tight tracking-tight sm:text-5xl">
                Your money deserves
                <span className="block bg-gradient-to-r from-violet-300 via-fuchsia-300 to-cyan-300 bg-clip-text text-transparent">
                  a smarter shield.
                </span>
              </h2>

              <p className="mt-6 max-w-lg text-sm leading-8 text-slate-400 sm:text-base">
                PayFlow AI demonstrates a security-focused fintech
                architecture with protected APIs, secure authentication
                and transaction validation.
              </p>

              <Link
                to="/register"
                className="mt-8 inline-flex items-center gap-3 rounded-xl bg-gradient-to-r from-violet-600 to-blue-600 px-6 py-4 text-sm font-semibold shadow-lg shadow-violet-950/30 transition hover:-translate-y-1 hover:brightness-110"
              >
                Explore PayFlow AI
                <ArrowRight size={18} />
              </Link>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              {[
                {
                  icon: Fingerprint,
                  title: 'Secure Authentication',
                  description: 'JWT-based authentication and BCrypt password encryption.',
                  color: 'text-violet-300',
                  bg: 'bg-violet-400/10',
                },
                {
                  icon: LockKeyhole,
                  title: 'Protected APIs',
                  description: 'Authenticated access to protected backend resources.',
                  color: 'text-cyan-300',
                  bg: 'bg-cyan-400/10',
                },
                {
                  icon: Server,
                  title: 'Microservices Architecture',
                  description: 'Modular services designed for independent responsibilities.',
                  color: 'text-blue-300',
                  bg: 'bg-blue-400/10',
                },
                {
                  icon: CheckCircle2,
                  title: 'Transaction Validation',
                  description: 'Input validation and controlled transaction processing.',
                  color: 'text-emerald-300',
                  bg: 'bg-emerald-400/10',
                },
              ].map(({ icon: Icon, title, description, color, bg }) => (
                <article
                  key={title}
                  className="group rounded-2xl border border-white/[0.08] bg-white/[0.035] p-5 transition duration-300 hover:-translate-y-1 hover:border-violet-400/30 hover:bg-white/[0.07]"
                >
                  <div className={`mb-5 inline-flex rounded-xl p-3 ${bg} ${color}`}>
                    <Icon size={23} />
                  </div>

                  <h3 className="text-sm font-bold text-white">{title}</h3>

                  <p className="mt-3 text-xs leading-6 text-slate-400">
                    {description}
                  </p>
                </article>
              ))}
            </div>
          </div>
        </div>
      </section>

      {/* Footer */}
      <footer className="relative border-t border-white/[0.07] px-6 py-8 sm:px-8">
        <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-5 sm:flex-row">
          <Link to="/" className="flex items-center gap-2.5">
            <div className="grid h-8 w-8 place-items-center rounded-lg bg-gradient-to-br from-violet-500 to-cyan-400">
              <Zap size={17} fill="white" />
            </div>
            <span className="font-bold">PayFlow <span className="text-violet-400">AI</span></span>
          </Link>

          <p className="text-center text-xs text-slate-500">
            © 2026 PayFlow AI · Educational fintech demonstration project
          </p>

          <div className="flex gap-5 text-xs text-slate-400">
            <Link to="/login" className="hover:text-white">Login</Link>
            <Link to="/register" className="hover:text-white">Register</Link>
          </div>
        </div>
      </footer>
    </main>
  )
}

export default Landing
