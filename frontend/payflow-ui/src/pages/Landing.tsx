
import {
  ArrowRight,
  ArrowUpRight,
  ShieldCheck,
  BrainCircuit,
  Wallet,
  Activity,
  LockKeyhole,
  ChartNoAxesCombined,
  Menu,
} from 'lucide-react'

const features = [
  {
    icon: Wallet,
    title: 'Smart Wallet Management',
    description:
      'Manage your wallets, balances and simulated transfers from one unified platform.',
  },
  {
    icon: BrainCircuit,
    title: 'Explainable Risk Analysis',
    description:
      'Understand transaction risk scores through transparent, rule-based demo analysis.',
  },
  {
    icon: ChartNoAxesCombined,
    title: 'Financial Insights',
    description:
      'Explore spending patterns, cash flow and financial activity with interactive charts.',
  },
  {
    icon: ShieldCheck,
    title: 'Security First',
    description:
      'Designed around authentication, transaction validation and secure backend architecture.',
  },
]

function Landing() {
  return (
    <main className="min-h-screen overflow-hidden bg-[#060913] text-[#E8ECF8]">
      {/* Navigation */}
      <nav className="mx-auto flex max-w-7xl items-center justify-between px-6 py-6 lg:px-10">
        <a href="/" className="flex items-center gap-3">
          <div className="h-10 w-10 rounded-xl bg-gradient-to-br from-violet-500 via-blue-500 to-cyan-400" />
          <span className="text-xl font-bold tracking-tight">
            PayFlow <span className="text-violet-400">AI</span>
          </span>
        </a>

        <div className="hidden items-center gap-9 text-sm text-slate-400 md:flex">
          <a href="#features" className="transition hover:text-white">Features</a>
          <a href="#about" className="transition hover:text-white">About</a>
          <a href="#security" className="transition hover:text-white">Security</a>
        </div>

        <div className="hidden items-center gap-3 sm:flex">
          <a href="/login" className="px-4 py-2 text-sm text-slate-300 hover:text-white">
            Login
          </a>
          <a
            href="/register"
            className="rounded-xl bg-violet-600 px-5 py-2.5 text-sm font-semibold transition hover:bg-violet-500"
          >
            Get Started <ArrowUpRight className="ml-1 inline" size={16} />
          </a>
        </div>

        <button className="rounded-lg border border-[#263252] p-2 sm:hidden" aria-label="Open navigation">
          <Menu size={21} />
        </button>
      </nav>

      {/* Hero */}
      <section id="about" className="relative mx-auto grid max-w-7xl items-center gap-16 px-6 pb-24 pt-20 lg:grid-cols-2 lg:px-10 lg:pt-28">
        <div className="pointer-events-none absolute -left-40 top-10 h-96 w-96 rounded-full bg-violet-600/10 blur-[120px]" />

        <div className="relative z-10">
          <div className="mb-7 inline-flex items-center gap-2 rounded-full border border-violet-500/30 bg-violet-500/10 px-4 py-2 text-xs font-medium text-violet-300">
            <Activity size={14} />
            Intelligent Payment & Financial Platform
          </div>

          <h1 className="max-w-2xl text-5xl font-bold leading-[1.12] tracking-tight sm:text-6xl lg:text-7xl">
            Your money,
            <span className="block bg-gradient-to-r from-violet-400 via-blue-400 to-cyan-300 bg-clip-text text-transparent">
              with intelligence.
            </span>
          </h1>

          <p className="mt-7 max-w-xl text-base leading-8 text-slate-400 sm:text-lg">
            Experience smarter payment management with digital wallets,
            transaction monitoring and explainable AI-powered financial insights.
          </p>

          <div className="mt-9 flex flex-wrap gap-4">
            <a
              href="/register"
              className="rounded-xl bg-gradient-to-r from-violet-600 to-blue-600 px-7 py-4 text-sm font-semibold shadow-lg shadow-violet-900/30 transition hover:-translate-y-1 hover:brightness-110"
            >
              Get Started <ArrowRight className="ml-2 inline" size={17} />
            </a>
            <a
              href="#features"
              className="rounded-xl border border-[#293454] bg-[#101A33] px-7 py-4 text-sm font-semibold text-slate-200 transition hover:border-violet-400/50"
            >
              Explore Features
            </a>
          </div>

          <div className="mt-10 flex flex-wrap gap-6 text-xs text-slate-500">
            <span className="flex items-center gap-2">
              <ShieldCheck size={15} className="text-emerald-400" />
              Security-focused architecture
            </span>
            <span className="flex items-center gap-2">
              <LockKeyhole size={15} className="text-cyan-400" />
              Demo environment
            </span>
          </div>
        </div>

        {/* Dashboard preview */}
        <div className="relative">
          <div className="absolute inset-0 rounded-full bg-blue-600/20 blur-[100px]" />

          <div className="relative rounded-3xl border border-[#29375d] bg-gradient-to-br from-[#121e3b] to-[#0b1226] p-6 shadow-2xl sm:p-8">
            <div className="flex items-center justify-between">
              <div>
                <p className="text-sm text-slate-400">Total demo balance</p>
                <h2 className="mt-2 text-3xl font-bold sm:text-4xl">₹4,28,650</h2>
              </div>
              <div className="rounded-2xl bg-violet-500/15 p-3 text-violet-300">
                <Wallet size={25} />
              </div>
            </div>

            <div className="mt-7 rounded-2xl border border-[#29375d] bg-[#0b142b] p-5">
              <div className="flex items-center justify-between">
                <span className="text-sm text-slate-400">Risk monitoring</span>
                <span className="rounded-full bg-amber-500/10 px-3 py-1 text-xs text-amber-300">
                  Demo mode
                </span>
              </div>
              <div className="mt-5 flex items-center gap-4">
                <div className="grid h-14 w-14 place-items-center rounded-full border-4 border-emerald-400/50 text-sm font-bold text-emerald-300">
                  12%
                </div>
                <div>
                  <p className="font-semibold">Low risk activity</p>
                  <p className="mt-1 text-xs text-slate-500">
                    Illustrative risk score
                  </p>
                </div>
              </div>
            </div>

            <div className="mt-5 grid grid-cols-2 gap-4">
              <div className="rounded-xl border border-[#29375d] bg-[#0b142b] p-4">
                <p className="text-xs text-slate-400">Income</p>
                <p className="mt-2 text-xl font-bold">₹1,84,200</p>
                <p className="mt-1 text-xs text-emerald-400">Demo data</p>
              </div>
              <div className="rounded-xl border border-[#29375d] bg-[#0b142b] p-4">
                <p className="text-xs text-slate-400">Expenses</p>
                <p className="mt-2 text-xl font-bold">₹96,430</p>
                <p className="mt-1 text-xs text-cyan-400">Demo data</p>
              </div>
            </div>
            <p className="mt-5 text-center text-xs text-slate-500">
              Illustrative dashboard preview · No real financial data
            </p>
          </div>
        </div>
      </section>

      {/* Features */}
      <section id="features" className="border-t border-[#1D2A4D] bg-[#0a1020] px-6 py-24 lg:px-10">
        <div className="mx-auto max-w-7xl">
          <div className="mx-auto max-w-2xl text-center">
            <p className="text-sm font-semibold uppercase tracking-[0.2em] text-violet-400">
              Platform capabilities
            </p>
            <h2 className="mt-4 text-3xl font-bold sm:text-4xl">
              Everything you need to understand your money
            </h2>
            <p className="mt-5 leading-7 text-slate-400">
              A unified fintech experience combining payment management,
              transaction visibility and intelligent analysis.
            </p>
          </div>

          <div className="mt-16 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
            {features.map((feature) => {
              const Icon = feature.icon
              return (
                <article
                  key={feature.title}
                  className="rounded-2xl border border-[#1D2A4D] bg-[#101A33] p-6 transition hover:-translate-y-1 hover:border-violet-500/50"
                >
                  <div className="mb-6 inline-flex rounded-xl bg-violet-500/10 p-3 text-violet-300">
                    <Icon size={24} />
                  </div>
                  <h3 className="text-lg font-semibold">{feature.title}</h3>
                  <p className="mt-3 text-sm leading-6 text-slate-400">
                    {feature.description}
                  </p>
                </article>
              )
            })}
          </div>
        </div>
      </section>

      {/* Security / CTA */}
      <section id="security" className="px-6 py-20 text-center">
        <div className="mx-auto max-w-3xl">
          <ShieldCheck className="mx-auto text-cyan-400" size={36} />
          <h2 className="mt-5 text-3xl font-bold">
            Built with security in mind.
          </h2>
          <p className="mt-4 leading-7 text-slate-400">
            PayFlow AI is a demonstration project. All balances, transfers
            and risk scores shown here are simulated. No real payments are processed.
          </p>
          <a
            href="/register"
            className="mt-8 inline-flex items-center rounded-xl bg-violet-600 px-7 py-3.5 text-sm font-semibold hover:bg-violet-500"
          >
            Explore PayFlow AI <ArrowRight className="ml-2" size={17} />
          </a>
        </div>
      </section>

      <footer className="border-t border-[#1D2A4D] px-6 py-7 text-center text-xs text-slate-500">
        © 2026 PayFlow AI · Educational fintech demonstration project
      </footer>
    </main>
  )
}

export default Landing
