import { useCallback, useEffect, useState } from 'react'
import axios from 'axios'
import { AlertCircle, ArrowDownLeft, ArrowUpRight, CreditCard, RefreshCw, Wallet } from 'lucide-react'
import {
  addDemoWalletFunds,
  createPayment,
  getPayment,
  getUserPayments,
  verifyRazorpayPayment,
  type Payment,
  type PaymentMethod,
} from '../services/paymentService'

declare global {
  interface Window {
    Razorpay?: new (options: Record<string, unknown>) => { open: () => void }
  }
}

const checkoutScript = 'https://checkout.razorpay.com/v1/checkout.js'

function formatMoney(amount: number, currency = 'INR') {
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency,
    minimumFractionDigits: 2,
  }).format(amount)
}

function formatDate(value: string) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return 'Date unavailable'
  return new Intl.DateTimeFormat('en-IN', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date)
}

function errorMessage(error: unknown) {
  if (axios.isAxiosError(error)) {
    if (error.response?.status === 401) return 'Session expired. Please log in again.'
    return error.response?.data?.detail || error.response?.data?.message || 'Payment request failed. Please try again.'
  }
  return error instanceof Error ? error.message : 'Something went wrong.'
}

function statusClass(status: string) {
  if (status === 'SUCCESS') return 'bg-emerald-500/10 text-emerald-400'
  if (status === 'FAILED') return 'bg-rose-500/10 text-rose-400'
  if (status === 'REQUIRES_RECONCILIATION') return 'bg-amber-500/10 text-amber-300'
  return 'bg-blue-500/10 text-blue-300'
}

function Payments() {
  const [amount, setAmount] = useState('')
  const [demoAmount, setDemoAmount] = useState('500')
  const [isFunding, setIsFunding] = useState(false)
  const [description, setDescription] = useState('Demo payment')
  const [method, setMethod] = useState<PaymentMethod>('UPI')
  const [payments, setPayments] = useState<Payment[]>([])
  const [isLoading, setIsLoading] = useState(true)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [upiPaymentToMonitor, setUpiPaymentToMonitor] = useState<{
    reference: string
    startedAt: number
  } | null>(null)

  const loadPayments = useCallback(async () => {
    try {
      const loadedPayments = await getUserPayments()
      setError('')
      setPayments(loadedPayments)
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }, [])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadPayments()
    }, 0)

    return () => window.clearTimeout(timer)
  }, [loadPayments])

  useEffect(() => {
    if (!upiPaymentToMonitor) return

    let stopped = false
    const startedAt = upiPaymentToMonitor.startedAt

    const poll = async () => {
      if (stopped) return

      if (Date.now() - startedAt >= 90_000) {
        stopped = true
        setUpiPaymentToMonitor(null)
        setNotice('Payment is still being verified. You can leave this page; PayFlow will continue reconciliation in the background.')
        await loadPayments()
        return
      }

      try {
        const updated = await getPayment(upiPaymentToMonitor.reference)
        if (stopped) return

        setPayments((current) => current.map((item) =>
          item.paymentReference === updated.paymentReference ? updated : item
        ))

        if (updated.status === 'SUCCESS' || updated.status === 'FAILED') {
          stopped = true
          setUpiPaymentToMonitor(null)
          setNotice(updated.status === 'SUCCESS'
            ? 'UPI payment successful.'
            : 'UPI payment failed.')
          return
        }
      } catch (requestError) {
        if (!stopped) setError(errorMessage(requestError))
      }

      if (!stopped && Date.now() - startedAt >= 90_000) {
        stopped = true
        setUpiPaymentToMonitor(null)
        setNotice('Payment is still being verified. You can leave this page; PayFlow will continue reconciliation in the background.')
        await loadPayments()
      }
    }

    void poll()
    const timer = window.setInterval(() => { void poll() }, 3000)

    return () => {
      stopped = true
      window.clearInterval(timer)
    }
  }, [upiPaymentToMonitor, loadPayments])

  const openRazorpayCheckout = async (payment: Payment) => {
    if (!payment.razorpayKeyId || !payment.razorpayOrderId) {
      setNotice('Payment created. Waiting for provider details; refresh its status shortly.')
      return
    }

    const script = document.createElement('script')
    script.src = checkoutScript
    script.async = true
    const loaded = await new Promise<boolean>((resolve) => {
      script.onload = () => resolve(true)
      script.onerror = () => resolve(false)
      document.body.appendChild(script)
    })

    if (!loaded || !window.Razorpay) {
      throw new Error('Unable to load Razorpay test checkout. Please try again.')
    }

    const checkout = new window.Razorpay({
      key: payment.razorpayKeyId,
      amount: Math.round(payment.amount * 100),
      currency: payment.currency,
      name: 'PayFlow AI',
      description: payment.description || 'Demo payment',
      order_id: payment.razorpayOrderId,
      theme: { color: '#8b5cf6' },
      handler: async (response: {
        razorpay_order_id: string
        razorpay_payment_id: string
        razorpay_signature: string
      }) => {
        try {
          const verified = await verifyRazorpayPayment(payment.paymentReference, {
            razorpayOrderId: response.razorpay_order_id,
            razorpayPaymentId: response.razorpay_payment_id,
            razorpaySignature: response.razorpay_signature,
          })
          setPayments((current) => current.map((item) =>
            item.paymentReference === verified.paymentReference ? verified : item
          ))
          if (verified.status === 'SUCCESS' || verified.status === 'FAILED') {
            setNotice(verified.status === 'SUCCESS' ? 'UPI payment successful.' : 'UPI payment failed.')
          } else {
            setNotice('Payment is processing. We are checking the status for up to 90 seconds.')
            setUpiPaymentToMonitor({ reference: payment.paymentReference, startedAt: Date.now() })
          }
          await loadPayments()
        } catch (verificationError) {
          setError(errorMessage(verificationError))
        }
      },
      modal: {
        ondismiss: () => {
          setNotice('Checkout closed. We will keep checking the payment status for up to 90 seconds.')
          setUpiPaymentToMonitor({ reference: payment.paymentReference, startedAt: Date.now() })
        },
      },
    })
    checkout.open()
  }

  const submitPayment = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const numericAmount = Number(amount)
    if (!Number.isFinite(numericAmount) || numericAmount <= 0 || Math.round(numericAmount * 100) !== numericAmount * 100) {
      setError('Enter a valid amount with up to 2 decimal places.')
      return
    }

    setIsSubmitting(true)
    setError('')
    setNotice('')
    try {
      const payment = await createPayment({
        amount: numericAmount,
        currency: 'INR',
        description: description.trim() || 'Demo payment',
        paymentMethod: method,
      })
      setPayments((current) => [payment, ...current.filter((item) => item.paymentReference !== payment.paymentReference)])
      setAmount('')
      if (method === 'UPI' && payment.status === 'PROCESSING') {
        await openRazorpayCheckout(payment)
      } else {
        setNotice(payment.status === 'SUCCESS'
          ? 'Wallet payment completed successfully.'
          : `Payment created with status: ${payment.status}`)
      }
      await loadPayments()
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsSubmitting(false)
    }
  }

  const submitDemoFunding = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const numericAmount = Number(demoAmount)
    if (!Number.isFinite(numericAmount) || numericAmount < 1 || numericAmount > 10000
      || Math.round(numericAmount * 100) !== numericAmount * 100) {
      setError('Enter a demo funding amount between ₹1 and ₹10,000 with up to 2 decimal places.')
      return
    }

    setIsFunding(true)
    setError('')
    setNotice('')
    try {
      const wallet = await addDemoWalletFunds(numericAmount)
      setNotice(`₹${numericAmount.toFixed(2)} demo funds added. New wallet balance: ${formatMoney(wallet.balance, wallet.currency)}.`)
    } catch (fundingError) {
      setError(errorMessage(fundingError))
    } finally {
      setIsFunding(false)
    }
  }

  const refreshPayment = async (reference: string) => {
    try {
      const updated = await getPayment(reference)
      setPayments((current) => current.map((item) => item.paymentReference === reference ? updated : item))
    } catch (requestError) {
      setError(errorMessage(requestError))
    }
  }

  return (
    <div className="mx-auto max-w-[1500px] space-y-7">
      <header>
        <p className="text-sm text-slate-400">Payment workspace</p>
        <h1 className="mt-1 text-2xl font-semibold tracking-tight sm:text-3xl">Payments</h1>
        <p className="mt-2 text-sm text-slate-400">Create and track simulated payments using the backend-supported methods.</p>
      </header>

      <div className="rounded-xl border border-cyan-500/20 bg-cyan-500/5 p-4 text-sm text-cyan-200">
        Sandbox only. No real money is transferred. Razorpay Checkout offers the payment methods enabled for your Test Mode account; wallet payments debit your demo wallet balance.
      </div>

      {error && <div role="alert" className="flex items-start gap-3 rounded-xl border border-rose-500/20 bg-rose-500/10 p-4 text-sm text-rose-300"><AlertCircle size={18} className="mt-0.5 shrink-0" />{error}</div>}
      {notice && <div role="status" className="rounded-xl border border-violet-500/20 bg-violet-500/10 p-4 text-sm text-violet-200">{notice}</div>}

      <form onSubmit={submitDemoFunding} className="rounded-2xl border border-emerald-500/20 bg-emerald-500/[0.04] p-5 sm:p-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="font-semibold text-emerald-200">Add demo money</h2>
            <p className="mt-1 text-xs text-slate-400">Sandbox wallet funding only · Maximum ₹10,000 per request</p>
          </div>
          <span className="rounded-full bg-emerald-500/10 px-3 py-1 text-xs font-semibold text-emerald-300">No real money</span>
        </div>
        <div className="mt-4 flex flex-col gap-3 sm:flex-row">
          <label className="sr-only" htmlFor="demo-funding-amount">Demo funding amount in INR</label>
          <input
            id="demo-funding-amount"
            type="number"
            min="1"
            max="10000"
            step="0.01"
            required
            value={demoAmount}
            onChange={(event) => setDemoAmount(event.target.value)}
            className="min-w-0 flex-1 rounded-xl border border-white/10 bg-[#0B1226] px-4 py-3 text-white outline-none transition focus:border-emerald-400"
          />
          <button type="submit" disabled={isFunding} className="rounded-xl bg-emerald-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-emerald-500 disabled:cursor-not-allowed disabled:opacity-50">
            {isFunding ? 'Adding demo funds…' : 'Add demo money'}
          </button>
        </div>
      </form>

      <section className="grid gap-5 xl:grid-cols-[minmax(0,1fr)_minmax(0,1.2fr)]">
        <form onSubmit={submitPayment} className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-5 sm:p-6">
          <div className="flex items-center gap-3">
            <div className="rounded-xl bg-violet-500/15 p-3 text-violet-300"><CreditCard size={21} /></div>
            <div><h2 className="font-semibold">Create a payment</h2><p className="mt-1 text-xs text-slate-400">Test environment transaction</p></div>
          </div>

          <label className="mt-6 block text-sm font-medium text-slate-300" htmlFor="payment-amount">Amount (INR)</label>
          <input id="payment-amount" inputMode="decimal" type="number" min="0.01" step="0.01" required value={amount} onChange={(event) => setAmount(event.target.value)} placeholder="e.g. 250.00" className="mt-2 w-full rounded-xl border border-white/10 bg-[#0B1226] px-4 py-3 text-white outline-none transition focus:border-violet-400" />

          <label className="mt-5 block text-sm font-medium text-slate-300" htmlFor="payment-description">Description</label>
          <input id="payment-description" maxLength={255} value={description} onChange={(event) => setDescription(event.target.value)} className="mt-2 w-full rounded-xl border border-white/10 bg-[#0B1226] px-4 py-3 text-white outline-none transition focus:border-violet-400" />

          <fieldset className="mt-5">
            <legend className="text-sm font-medium text-slate-300">Payment method</legend>
            <div className="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-2">
              <button type="button" onClick={() => setMethod('UPI')} className={`rounded-xl border p-4 text-left transition ${method === 'UPI' ? 'border-violet-400 bg-violet-500/10' : 'border-white/10 bg-[#0B1226] hover:border-white/20'}`}>
                <ArrowDownLeft size={19} className="mb-3 text-violet-300" /><span className="block text-sm font-semibold">Razorpay Checkout</span><span className="mt-1 block text-xs text-slate-400">UPI · Cards · Netbanking*</span>
              </button>
              <button type="button" onClick={() => setMethod('WALLET')} className={`rounded-xl border p-4 text-left transition ${method === 'WALLET' ? 'border-violet-400 bg-violet-500/10' : 'border-white/10 bg-[#0B1226] hover:border-white/20'}`}>
                <Wallet size={19} className="mb-3 text-violet-300" /><span className="block text-sm font-semibold">Pay from wallet</span><span className="mt-1 block text-xs text-slate-400">Uses demo balance</span>
              </button>
            </div>
            <p className="mt-2 text-[11px] leading-5 text-slate-500">*Available methods depend on Razorpay account configuration and Test Mode support.</p>
          </fieldset>

          <button type="submit" disabled={isSubmitting} className="mt-6 w-full rounded-xl bg-gradient-to-r from-violet-600 to-blue-500 px-5 py-3 text-sm font-semibold text-white transition hover:brightness-110 disabled:cursor-not-allowed disabled:opacity-50">
            {isSubmitting ? 'Processing…' : method === 'UPI' ? 'Continue to Razorpay Checkout' : 'Pay with wallet'}
          </button>
        </form>

        <section className="rounded-2xl border border-white/[0.07] bg-[#101A33] p-5 sm:p-6">
          <div className="flex items-center justify-between gap-3">
            <div><h2 className="font-semibold">Payment history</h2><p className="mt-1 text-xs text-slate-400">Latest payments for your account</p></div>
            <button type="button" onClick={() => void loadPayments()} disabled={isLoading} aria-label="Refresh payment history" className="rounded-lg border border-white/10 p-2 text-slate-300 hover:bg-white/5 disabled:opacity-50"><RefreshCw size={16} className={isLoading ? 'animate-spin' : ''} /></button>
          </div>

          {isLoading ? <p className="py-12 text-center text-sm text-slate-400">Loading payment history…</p> : payments.length === 0 ? <p className="py-12 text-center text-sm text-slate-400">No payments found.</p> : (
            <div className="mt-4 divide-y divide-white/[0.06]">
              {payments.map((payment) => (
                <div key={payment.paymentReference} className="flex min-w-0 flex-col items-start gap-3 py-4 sm:flex-row sm:items-center sm:justify-between">
                  <div className="flex min-w-0 items-center gap-3">
                    <div className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl ${payment.paymentMethod === 'WALLET' ? 'bg-violet-500/10 text-violet-300' : 'bg-blue-500/10 text-blue-300'}`}>
                      {payment.paymentMethod === 'WALLET' ? <Wallet size={18} /> : <ArrowUpRight size={18} />}
                    </div>
                    <div className="min-w-0"><p className="truncate text-sm font-medium">{payment.description || payment.paymentMethod}</p><p className="mt-1 truncate text-[11px] text-slate-500">{payment.paymentReference}</p><p className="mt-1 text-xs text-slate-400">{payment.paymentMethod} · {formatDate(payment.createdAt)}</p></div>
                  </div>
                  <div className="w-full min-w-0 text-left sm:w-auto sm:shrink-0 sm:text-right"><p className="text-sm font-semibold">{formatMoney(payment.amount, payment.currency)}</p><span className={`mt-1 inline-block max-w-full whitespace-normal break-words rounded-full px-2 py-1 text-[10px] font-semibold ${statusClass(payment.status)}`}>{payment.status === 'REQUIRES_RECONCILIATION' ? 'STILL VERIFYING' : payment.status.replaceAll('_', ' ')}</span>{(payment.status === 'PROCESSING' || payment.status === 'REQUIRES_RECONCILIATION') && <button type="button" onClick={() => void refreshPayment(payment.paymentReference)} className="mt-2 block text-xs text-violet-300 hover:text-violet-200">Refresh status</button>}</div>
                </div>
              ))}
            </div>
          )}
        </section>
      </section>
    </div>
  )
}

export default Payments
