
import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { getAuthErrorMessage, loginUser } from '../services/authService'
import {
  ArrowLeft,
  ArrowRight,
  Eye,
  EyeOff,
  Fingerprint,
  LockKeyhole,
  Mail,
  ShieldCheck,
  Sparkles,
  Zap,
} from 'lucide-react'

function Login() {
  const [showPassword, setShowPassword] = useState(false)
  const [error, setError] = useState(() =>
    new URLSearchParams(window.location.search).get('session') === 'expired'
      ? 'Your session has expired. Please log in again.'
      : '',
  )
  const [success, setSuccess] = useState(false)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const navigate = useNavigate()

  const [form, setForm] = useState({
    email: '',
    password: '',
  })

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault()
    setError('')
    setSuccess(false)

    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) {
      setError('Please enter a valid email address.')
      return
    }

    if (form.password.length < 8) {
      setError('Password must contain at least 8 characters.')
      return
    }

    setIsSubmitting(true)

    try {
      await loginUser({
        email: form.email.trim(),
        password: form.password,
      })
      navigate('/dashboard', { replace: true })
    } catch (requestError) {
      setError(getAuthErrorMessage(requestError))
    } finally {
      setIsSubmitting(false)
    }
  }

  const inputClass =
    'w-full rounded-xl border border-white/[0.09] bg-[#090E1D]/80 py-3.5 pl-12 pr-12 text-sm text-white outline-none transition duration-300 placeholder:text-slate-600 focus:border-violet-500/70 focus:ring-4 focus:ring-violet-500/10'

  return (
    <main className="relative flex min-h-[100svh] max-lg:h-[100svh] overflow-x-hidden overflow-y-auto bg-[#060913] text-white">

      {/* Background effects */}
      <div className="pointer-events-none absolute -left-40 top-0 h-[450px] w-[450px] rounded-full bg-violet-600/10 blur-[140px]" />
      <div className="pointer-events-none absolute -right-40 bottom-0 h-[450px] w-[450px] rounded-full bg-blue-500/10 blur-[140px]" />

      {/* Back to home */}
      <Link
        to="/"
        className="absolute left-5 top-6 z-20 inline-flex items-center gap-2 text-sm text-slate-400 transition hover:text-white sm:left-10 sm:top-8"
      >
        <ArrowLeft size={17} />
        Back to home
      </Link>

      <div className="relative z-10 mx-auto grid min-h-[100svh] w-full max-w-7xl items-center gap-8 px-5 pb-10 pt-20 lg:grid-cols-2 lg:gap-12 lg:px-10 lg:py-7">

        {/* Left section */}
        <section className="hidden lg:block">
          <div className="mb-7 inline-flex items-center gap-2 rounded-full border border-violet-400/20 bg-violet-500/[0.08] px-4 py-2 text-xs font-medium text-violet-300">
            <Sparkles size={14} />
            Intelligent Finance Management
          </div>

          <h1 className="max-w-xl text-5xl font-semibold leading-[1.15] tracking-tight xl:text-6xl">
            Your finances,
            <br />
            <span className="bg-gradient-to-r from-violet-400 via-blue-400 to-cyan-300 bg-clip-text text-transparent">
              in a smarter flow.
            </span>
          </h1>

          <p className="mt-5 max-w-lg text-sm leading-7 text-slate-400">
            Take control of your money with intelligent insights,
            secure transactions and a financial experience designed
            around you.
          </p>

          {/* Feature cards */}
          <div className="mt-8 space-y-3">
            <div className="flex items-center gap-4 rounded-2xl border border-white/[0.07] bg-white/[0.025] p-4">
              <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-violet-500/15 text-violet-300">
                <Fingerprint size={21} />
              </div>
              <div>
                <h3 className="text-sm font-semibold">Secure by design</h3>
                <p className="mt-1 text-xs text-slate-500">
                  Authentication and protected APIs
                </p>
              </div>
            </div>

            <div className="flex items-center gap-4 rounded-2xl border border-white/[0.07] bg-white/[0.025] p-4">
              <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-blue-500/15 text-blue-300">
                <Zap size={21} />
              </div>
              <div>
                <h3 className="text-sm font-semibold">AI-powered insights</h3>
                <p className="mt-1 text-xs text-slate-500">
                  Smarter understanding of your transactions
                </p>
              </div>
            </div>
          </div>

          <div className="mt-8 flex items-center gap-3 text-xs text-slate-500">
            <ShieldCheck size={16} className="text-emerald-400" />
            Built with security-focused architecture
          </div>
        </section>

        {/* Login card */}
        <section className="mx-auto w-full max-w-md">

          {/* Mobile brand */}
          <div className="mb-5 text-center lg:hidden">
            <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-2xl bg-gradient-to-br from-violet-500 via-blue-500 to-cyan-400 shadow-lg shadow-violet-900/30">
              <ShieldCheck size={25} />
            </div>
            <h2 className="text-xl font-bold tracking-tight">
              PayFlow <span className="text-violet-400">AI</span>
            </h2>
          </div>

          <div className="rounded-[28px] border border-white/[0.09] bg-gradient-to-b from-[#11182B]/95 to-[#0A1020]/95 p-5 shadow-[0_25px_100px_rgba(0,0,0,0.4)] backdrop-blur-2xl sm:p-7">

            <div className="mb-5">
              <div className="mb-4 hidden h-10 w-10 items-center justify-center rounded-xl bg-gradient-to-br from-violet-500 to-blue-500 lg:flex">
                <ShieldCheck size={22} />
              </div>

              <div className="mb-3 inline-flex items-center gap-2 rounded-full border border-emerald-400/15 bg-emerald-400/[0.07] px-3 py-1 text-[10px] font-semibold uppercase tracking-wider text-emerald-300">
                <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
                Secure access
              </div>

              <h2 className="text-3xl font-semibold tracking-tight">
                Welcome back
              </h2>

              <p className="mt-2 text-sm text-slate-400">
                Sign in to continue to your PayFlow AI account.
              </p>
            </div>

            <form onSubmit={handleSubmit} className="space-y-4">

              {/* Email */}
              <div>
                <label
                  htmlFor="email"
                  className="mb-2 block text-sm font-medium text-slate-300"
                >
                  Email address
                </label>

                <div className="relative">
                  <Mail
                    size={18}
                    className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-500"
                  />

                  <input
                    id="email"
                    type="email"
                    autoComplete="email"
                    placeholder="you@example.com"
                    value={form.email}
                    onChange={(e) => {
                      setForm((previous) => ({
                        ...previous,
                        email: e.target.value,
                      }))
                      setError('')
                      setSuccess(false)
                    }}
                    className={inputClass}
                    required
                  />
                </div>
              </div>

              {/* Password */}
              <div>
                <div className="mb-2 flex items-center justify-between">
                  <label
                    htmlFor="password"
                    className="text-sm font-medium text-slate-300"
                  >
                    Password
                  </label>

                  <button
                    type="button"
                    onClick={() => {
                      setError(
                        'Password recovery will be available after backend integration.',
                      )
                      setSuccess(false)
                    }}
                    className="text-xs text-violet-400 transition hover:text-violet-300"
                  >
                    Forgot password?
                  </button>
                </div>

                <div className="relative">
                  <LockKeyhole
                    size={18}
                    className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-500"
                  />

                  <input
                    id="password"
                    type={showPassword ? 'text' : 'password'}
                    autoComplete="current-password"
                    placeholder="Enter your password"
                    value={form.password}
                    onChange={(e) => {
                      setForm((previous) => ({
                        ...previous,
                        password: e.target.value,
                      }))
                      setError('')
                      setSuccess(false)
                    }}
                    className={inputClass}
                    required
                  />

                  <button
                    type="button"
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    onClick={() => setShowPassword((previous) => !previous)}
                    className="absolute right-4 top-1/2 -translate-y-1/2 text-slate-500 transition hover:text-white"
                  >
                    {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                  </button>
                </div>
              </div>

              {/* Error */}
              {error && (
                <p
                  role="alert"
                  className="rounded-xl border border-rose-500/20 bg-rose-500/[0.08] p-3 text-xs leading-5 text-rose-300"
                >
                  {error}
                </p>
              )}

              {/* Demo success */}
              {success && (
                <p
                  role="status"
                  className="rounded-xl border border-emerald-500/20 bg-emerald-500/[0.08] p-3 text-xs leading-5 text-emerald-300"
                >
                  Demo validation successful! Real backend authentication is
                  not connected yet.
                </p>
              )}

              {/* Submit */}
              <button
                type="submit"
                disabled={isSubmitting}
                className="group flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-violet-600 via-blue-600 to-blue-500 py-3.5 text-sm font-semibold shadow-lg shadow-violet-900/20 transition duration-300 hover:-translate-y-0.5 hover:brightness-110 disabled:cursor-not-allowed disabled:opacity-60"
              >
                {isSubmitting ? 'Signing in...' : 'Login to Account'}
                <ArrowRight
                  size={17}
                  className="transition-transform group-hover:translate-x-1"
                />
              </button>
            </form>

            <div className="my-5 flex items-center gap-4">
              <div className="h-px flex-1 bg-white/[0.08]" />
              <span className="text-[10px] uppercase tracking-widest text-slate-600">
                New to PayFlow?
              </span>
              <div className="h-px flex-1 bg-white/[0.08]" />
            </div>

            <p className="text-center text-sm text-slate-400">
              Don't have an account?{' '}
              <Link
                to="/register"
                className="font-semibold text-violet-400 transition hover:text-violet-300"
              >
                Create account
              </Link>
            </p>

            <div className="mt-5 rounded-xl border border-white/[0.06] bg-white/[0.025] p-3 text-center">
              <p className="text-[11px] leading-5 text-slate-500">
                Secured by PayFlow AI Identity Service. Your session tokens
                are kept for this browser session only.
              </p>
            </div>
          </div>

          <p className="mt-4 text-center text-[11px] text-slate-600">
            © 2026 PayFlow AI · Educational fintech demonstration
          </p>
        </section>
      </div>
    </main>
  )
}

export default Login
