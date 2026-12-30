import { ShieldCheck, UserRound, Mail, Info } from 'lucide-react'
import { getStoredUser } from '../lib/authStorage'

function Settings() {
  const user = getStoredUser()

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div>
        <p className="text-sm text-slate-400">Manage your account</p>
        <h2 className="mt-1 text-2xl font-bold text-white">Settings</h2>
        <p className="mt-2 text-sm text-slate-400">Review your PayFlow AI account details and session information.</p>
      </div>

      <section className="rounded-2xl border border-[#1D2A4D] bg-[#101A33] p-5 sm:p-6">
        <div className="mb-5 flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-violet-500/15 text-violet-300"><UserRound size={20} /></div>
          <div>
            <h3 className="font-semibold text-white">Account information</h3>
            <p className="text-xs text-slate-400">Details from your signed-in account</p>
          </div>
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          <div className="rounded-xl border border-white/[0.06] bg-[#090E1D]/70 p-4">
            <div className="mb-2 flex items-center gap-2 text-xs text-slate-400"><UserRound size={14} /> Full name</div>
            <p className="break-words text-sm font-medium text-white">{user?.fullName || 'Not available'}</p>
          </div>
          <div className="rounded-xl border border-white/[0.06] bg-[#090E1D]/70 p-4">
            <div className="mb-2 flex items-center gap-2 text-xs text-slate-400"><Mail size={14} /> Email address</div>
            <p className="break-all text-sm font-medium text-white">{user?.email || 'Not available'}</p>
          </div>
        </div>
      </section>

      <section className="rounded-2xl border border-[#1D2A4D] bg-[#101A33] p-5 sm:p-6">
        <div className="mb-4 flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-emerald-500/10 text-emerald-300"><ShieldCheck size={20} /></div>
          <div>
            <h3 className="font-semibold text-white">Session and security</h3>
            <p className="text-xs text-slate-400">How this demo keeps your session</p>
          </div>
        </div>
        <div className="rounded-xl border border-emerald-500/15 bg-emerald-500/[0.05] p-4">
          <p className="text-sm font-medium text-emerald-300">Browser session storage</p>
          <p className="mt-1 text-xs leading-5 text-slate-400">Your authentication session is stored for this browser session. Logging out clears the stored session tokens and account details from this browser.</p>
        </div>
      </section>

      <div className="flex items-start gap-3 rounded-xl border border-cyan-500/15 bg-cyan-500/[0.04] p-4 text-xs leading-5 text-slate-400">
        <Info size={17} className="mt-0.5 shrink-0 text-cyan-300" />
        <p>Password changes, profile editing, and appearance preferences are not available yet because the required backend functionality is not integrated.</p>
      </div>
    </div>
  )
}

export default Settings
