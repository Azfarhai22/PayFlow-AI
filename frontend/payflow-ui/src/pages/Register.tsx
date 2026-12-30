
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { getAuthErrorMessage, registerUser } from '../services/authService'
import {
  ArrowLeft,
  ArrowRight,
  Apple,
  Eye,
  EyeOff,
  Fingerprint,
  LockKeyhole,
  Mail,
  ShieldCheck,
  Sparkles,
  User,
  Zap,
} from 'lucide-react'

function Register() {
  const [showPassword, setShowPassword] = useState(false)
  const [showConfirmPassword, setShowConfirmPassword] = useState(false)
  const [acceptTerms, setAcceptTerms] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState(false)
  const [socialNotice, setSocialNotice] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)

  const [form, setForm] = useState({
    fullName: '',
    email: '',
    password: '',
    confirmPassword: '',
  })

  const updateField = (field: keyof typeof form, value: string) => {
    setForm((previous) => ({ ...previous, [field]: value }))
    setError('')
    setSuccess(false)
    setSocialNotice('')
  }

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault()
    setError('')
    setSuccess(false)
    setSocialNotice('')

    if (form.fullName.trim().length < 2) {
      setError('Please enter your full name.')
      return
    }

    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) {
      setError('Please enter a valid email address.')
      return
    }

    if (form.password.length < 8) {
      setError('Password must contain at least 8 characters.')
      return
    }

    if (form.password !== form.confirmPassword) {
      setError('Passwords do not match.')
      return
    }

    if (!acceptTerms) {
      setError('Please accept the Terms and Conditions.')
      return
    }

    setIsSubmitting(true)

    try {
      await registerUser({
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        password: form.password,
      })
      setSuccess(true)
      setForm((previous) => ({
        ...previous,
        password: '',
        confirmPassword: '',
      }))
    } catch (requestError) {
      setError(getAuthErrorMessage(requestError))
    } finally {
      setIsSubmitting(false)
    }
  }

  const handleSocialSignup = (provider: string) => {
    setError('')
    setSuccess(false)
    setSocialNotice(
      `${provider} sign-up will be available after OAuth integration.`,
    )
  }

  const inputClass =
    'w-full rounded-xl border border-white/[0.09] bg-[#090E1D]/80 py-2.5 pl-10 pr-10 text-sm text-white outline-none transition duration-300 placeholder:text-slate-600 focus:border-violet-500/70 focus:ring-4 focus:ring-violet-500/10'

  return (
    <main className="relative flex min-h-[100svh] max-lg:h-[100svh] overflow-x-hidden overflow-y-auto bg-[#060913] text-white">

      {/* Background effects */}
      <div className="pointer-events-none absolute -left-40 top-0 h-[450px] w-[450px] rounded-full bg-violet-600/10 blur-[140px]" />
      <div className="pointer-events-none absolute -right-40 bottom-0 h-[450px] w-[450px] rounded-full bg-blue-500/10 blur-[140px]" />

      {/* Back to home */}
      <Link
        to="/"
        className="absolute left-5 top-5 z-20 inline-flex items-center gap-2 text-sm text-slate-400 transition hover:text-white sm:left-10"
      >
        <ArrowLeft size={17} />
        Back to home
      </Link>

      <div className="relative z-10 mx-auto grid min-h-[100svh] w-full max-w-7xl items-center gap-6 px-5 pb-5 pt-14 lg:grid-cols-2 lg:gap-10 lg:px-10 lg:py-5">

        {/* LEFT SIDE */}
        <section className="hidden lg:block">
          <div className="mb-5 inline-flex items-center gap-2 rounded-full border border-violet-400/20 bg-violet-500/[0.08] px-4 py-2 text-xs font-medium text-violet-300">
            <Sparkles size={14} />
            Start Your Financial Journey
          </div>

          <h1 className="max-w-xl text-5xl font-semibold leading-[1.15] tracking-tight xl:text-6xl">
            Money moves.
            <br />
            <span className="bg-gradient-to-r from-violet-400 via-blue-400 to-cyan-300 bg-clip-text text-transparent">
              Smarter decisions.
            </span>
          </h1>

          <p className="mt-4 max-w-lg text-sm leading-7 text-slate-400">
            Take control of your financial world with intelligent
            insights, secure payments and a smarter way to manage
            your money.
          </p>

          {/* Feature cards */}
          <div className="mt-6 space-y-2.5">
            <div className="flex items-center gap-4 rounded-2xl border border-white/[0.07] bg-white/[0.025] p-3.5">
              <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-violet-500/15 text-violet-300">
                <Fingerprint size={20} />
              </div>
              <div>
                <h3 className="text-sm font-semibold">
                  Security-first experience
                </h3>
                <p className="mt-1 text-xs text-slate-500">
                  Protected authentication and APIs
                </p>
              </div>
            </div>

            <div className="flex items-center gap-4 rounded-2xl border border-white/[0.07] bg-white/[0.025] p-3.5">
              <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-blue-500/15 text-blue-300">
                <Zap size={20} />
              </div>
              <div>
                <h3 className="text-sm font-semibold">
                  AI-powered finance
                </h3>
                <p className="mt-1 text-xs text-slate-500">
                  Intelligent transaction insights
                </p>
              </div>
            </div>

            <div className="flex items-center gap-4 rounded-2xl border border-white/[0.07] bg-white/[0.025] p-3.5">
              <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-cyan-500/15 text-cyan-300">
                <ShieldCheck size={20} />
              </div>
              <div>
                <h3 className="text-sm font-semibold">
                  One connected platform
                </h3>
                <p className="mt-1 text-xs text-slate-500">
                  Your financial activity in one place
                </p>
              </div>
            </div>
          </div>

          <div className="mt-6 flex items-center gap-3 text-xs text-slate-500">
            <ShieldCheck size={16} className="text-emerald-400" />
            Built with security-focused architecture
          </div>
        </section>

        {/* RIGHT SIDE */}
        <section className="mx-auto w-full max-w-md">

          {/* Mobile brand */}
          <div className="mb-5 text-center lg:hidden">
            <div className="mx-auto mb-3 flex h-11 w-11 items-center justify-center rounded-2xl bg-gradient-to-br from-violet-500 via-blue-500 to-cyan-400">
              <ShieldCheck size={23} />
            </div>
            <h2 className="text-xl font-bold">
              PayFlow <span className="text-violet-400">AI</span>
            </h2>
          </div>

          <div className="rounded-[26px] border border-white/[0.09] bg-gradient-to-b from-[#11182B]/95 to-[#0A1020]/95 p-4 shadow-[0_25px_100px_rgba(0,0,0,0.4)] backdrop-blur-2xl sm:p-5">

            {/* Heading */}
            <div className="mb-3">
              <div className="mb-3 hidden h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-violet-500 to-blue-500 lg:flex">
                <ShieldCheck size={19} />
              </div>

              <div className="mb-1.5 inline-flex items-center gap-2 rounded-full border border-emerald-400/15 bg-emerald-400/[0.07] px-3 py-1 text-[10px] font-semibold uppercase tracking-wider text-emerald-300">
                <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
                Create your account
              </div>

              <h2 className="text-2xl font-semibold tracking-tight">
                Get started
              </h2>

              <p className="mt-1 text-xs text-slate-400">
                Join PayFlow AI and manage money smarter.
              </p>
            </div>

            {/* Social signup */}
            <div className="grid grid-cols-2 gap-2.5">
              <button
                type="button"
                onClick={() => handleSocialSignup('Google')}
                className="flex items-center justify-center gap-2 rounded-xl border border-white/[0.10] bg-white/[0.035] px-2 py-2.5 text-xs font-medium text-slate-200 transition hover:border-white/20 hover:bg-white/[0.07]"
              >
                <svg viewBox="0 0 48 48" className="h-5 w-5 shrink-0" aria-hidden="true">
                  <path fill="#EA4335" d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5Z" />
                  <path fill="#4285F4" d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.76 7.18l7.73 6C44.42 38.09 46.98 31.95 46.98 24.55Z" />
                  <path fill="#FBBC05" d="M10.53 28.59a14.4 14.4 0 0 1 0-9.18l-7.98-6.19a23.98 23.98 0 0 0 0 21.56l7.98-6.19Z" />
                  <path fill="#34A853" d="M24 48c6.47 0 11.93-2.13 15.91-5.8l-7.73-6c-2.14 1.45-4.89 2.3-8.18 2.3-6.26 0-11.57-4.22-13.46-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48Z" />
                </svg>
                Google
              </button>

              <button
                type="button"
                onClick={() => handleSocialSignup('Apple')}
                className="flex items-center justify-center gap-2 rounded-xl border border-white/[0.10] bg-white/[0.035] px-2 py-2.5 text-xs font-medium text-slate-200 transition hover:border-white/20 hover:bg-white/[0.07]"
              >
                <Apple size={18} />
                Apple
              </button>
            </div>

            {/* Divider */}
            <div className="my-2.5 flex items-center gap-3">
              <div className="h-px flex-1 bg-white/[0.09]" />
              <span className="text-[9px] font-medium uppercase tracking-widest text-slate-500">
                Or sign up with email
              </span>
              <div className="h-px flex-1 bg-white/[0.09]" />
            </div>

            {/* Registration form */}
            <form onSubmit={handleSubmit} className="space-y-2.5">

              {/* Full name */}
              <div>
                <label htmlFor="fullName" className="mb-1 block text-xs font-medium text-slate-300">
                  Full name
                </label>
                <div className="relative">
                  <User size={16} className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-500" />
                  <input
                    id="fullName"
                    type="text"
                    autoComplete="name"
                    placeholder="Enter your full name"
                    value={form.fullName}
                    onChange={(e) => updateField('fullName', e.target.value)}
                    className={inputClass}
                    required
                  />
                </div>
              </div>

              {/* Email */}
              <div>
                <label htmlFor="email" className="mb-1 block text-xs font-medium text-slate-300">
                  Email address
                </label>
                <div className="relative">
                  <Mail size={16} className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-500" />
                  <input
                    id="email"
                    type="email"
                    autoComplete="email"
                    placeholder="you@example.com"
                    value={form.email}
                    onChange={(e) => updateField('email', e.target.value)}
                    className={inputClass}
                    required
                  />
                </div>
              </div>

              {/* Password */}
              <div>
                <label htmlFor="password" className="mb-1 block text-xs font-medium text-slate-300">
                  Password
                </label>
                <div className="relative">
                  <LockKeyhole size={16} className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-500" />
                  <input
                    id="password"
                    type={showPassword ? 'text' : 'password'}
                    autoComplete="new-password"
                    placeholder="At least 8 characters"
                    value={form.password}
                    onChange={(e) => updateField('password', e.target.value)}
                    className={inputClass}
                    required
                  />
                  <button
                    type="button"
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    onClick={() => setShowPassword((previous) => !previous)}
                    className="absolute right-4 top-1/2 -translate-y-1/2 text-slate-500 hover:text-white"
                  >
                    {showPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                  </button>
                </div>
              </div>

              {/* Confirm password */}
              <div>
                <label htmlFor="confirmPassword" className="mb-1 block text-xs font-medium text-slate-300">
                  Confirm password
                </label>
                <div className="relative">
                  <LockKeyhole size={16} className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-500" />
                  <input
                    id="confirmPassword"
                    type={showConfirmPassword ? 'text' : 'password'}
                    autoComplete="new-password"
                    placeholder="Re-enter your password"
                    value={form.confirmPassword}
                    onChange={(e) => updateField('confirmPassword', e.target.value)}
                    className={inputClass}
                    required
                  />
                  <button
                    type="button"
                    aria-label={showConfirmPassword ? 'Hide password' : 'Show password'}
                    onClick={() => setShowConfirmPassword((previous) => !previous)}
                    className="absolute right-4 top-1/2 -translate-y-1/2 text-slate-500 hover:text-white"
                  >
                    {showConfirmPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                  </button>
                </div>
              </div>

              {/* Terms */}
              <label className="flex cursor-pointer items-start gap-2 text-[10px] leading-4 text-slate-400">
                <input
                  type="checkbox"
                  checked={acceptTerms}
                  onChange={(e) => {
                    setAcceptTerms(e.target.checked)
                    setError('')
                    setSuccess(false)
                    setSocialNotice('')
                  }}
                  className="mt-0.5 h-3.5 w-3.5 shrink-0 accent-violet-500"
                />
                <span>
                  I agree to the Terms and Conditions and understand this
                  is an educational fintech demonstration.
                </span>
              </label>

              {/* Messages */}
              {error && (
                <p role="alert" className="rounded-xl border border-rose-500/20 bg-rose-500/[0.08] p-2.5 text-xs leading-4 text-rose-300">
                  {error}
                </p>
              )}

              {success && (
                <p role="status" className="rounded-xl border border-emerald-500/20 bg-emerald-500/[0.08] p-2.5 text-xs leading-4 text-emerald-300">
                  Your account has been created successfully. You can now log in.
                </p>
              )}

              {socialNotice && (
                <p role="status" className="rounded-xl border border-blue-500/20 bg-blue-500/[0.08] p-2.5 text-xs leading-4 text-blue-300">
                  {socialNotice}
                </p>
              )}

              {/* Submit */}
              <button
                type="submit"
                disabled={isSubmitting}
                className="group flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-violet-600 via-blue-600 to-blue-500 py-3 text-sm font-semibold shadow-lg shadow-violet-900/20 transition duration-300 hover:-translate-y-0.5 hover:brightness-110 disabled:cursor-not-allowed disabled:opacity-60"
              >
                {isSubmitting ? 'Creating account...' : 'Create Account'}
                <ArrowRight size={16} className="transition-transform group-hover:translate-x-1" />
              </button>
            </form>

            {/* Login link */}
            <p className="mt-3 text-center text-xs text-slate-400">
              Already have an account?{' '}
              <Link to="/login" className="font-semibold text-violet-400 transition hover:text-violet-300">
                Login
              </Link>
            </p>

            {/* Compact demo note */}
            <p className="mt-2 text-center text-[9px] leading-4 text-slate-600">
              Email registration is secured by PayFlow AI Identity Service. Social sign-in is not enabled yet.
            </p>
          </div>

          <p className="mt-2 text-center text-[10px] text-slate-600">
            © 2026 PayFlow AI · Educational fintech demonstration
          </p>
        </section>
      </div>
    </main>
  )
}

export default Register
