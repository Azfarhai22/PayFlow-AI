
import { NavLink } from 'react-router-dom'
import {
  LayoutDashboard,
  Wallet,
  ArrowLeftRight,
  History,
  ShieldAlert,
  BrainCircuit,
  Settings,
  Activity,
  X,
  Zap,
} from 'lucide-react'
import type { LucideIcon } from 'lucide-react'

interface SidebarProps {
  isOpen?: boolean
  onClose?: () => void
}

interface NavigationItem {
  label: string
  path: string
  icon: LucideIcon
}

const navigationItems: NavigationItem[] = [
  { label: 'Dashboard', path: '/dashboard', icon: LayoutDashboard },
  { label: 'Wallets', path: '/wallets', icon: Wallet },
  { label: 'Transfers', path: '/transfers', icon: ArrowLeftRight },
  { label: 'History', path: '/transactions', icon: History },
  { label: 'Risk Lens', path: '/risk', icon: ShieldAlert },
  { label: 'Insights', path: '/insights', icon: BrainCircuit },
]

const managementItems: NavigationItem[] = [
  { label: 'Settings', path: '/settings', icon: Settings },
  { label: 'Monitoring', path: '/monitoring', icon: Activity },
]

function Sidebar({ isOpen = false, onClose }: SidebarProps) {
  const linkClass = ({ isActive }: { isActive: boolean }) =>
    `flex items-center gap-3 rounded-xl px-4 py-3 text-sm font-medium transition-all ${
      isActive
        ? 'border border-violet-500/20 bg-violet-500/15 text-violet-300'
        : 'text-slate-400 hover:bg-[#18233e] hover:text-white'
    }`

  const renderItems = (items: NavigationItem[]) =>
    items.map(({ label, path, icon: Icon }) => (
      <NavLink
        key={path}
        to={path}
        end
        onClick={onClose}
        className={linkClass}
      >
        <Icon size={19} />
        <span>{label}</span>
      </NavLink>
    ))

  return (
    <>
      {isOpen && (
        <button
          type="button"
          aria-label="Close navigation"
          onClick={onClose}
          className="fixed inset-0 z-40 bg-black/60 lg:hidden"
        />
      )}

      <aside
        className={`fixed inset-y-0 left-0 z-50 flex h-screen w-64 flex-col border-r border-[#1D2A4D] bg-[#0B1226] transition-transform duration-300 lg:fixed lg:top-0 lg:h-screen lg:translate-x-0 ${
          isOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        {/* Brand */}
        <div className="flex h-20 shrink-0 items-center justify-between border-b border-[#1D2A4D] px-6">
          <NavLink to="/" className="flex items-center gap-3">
            <div className="h-9 w-9 rounded-xl bg-gradient-to-br from-violet-500 via-blue-500 to-cyan-400" />
            <span className="text-lg font-bold text-white">
              PayFlow <span className="text-violet-400">AI</span>
            </span>
          </NavLink>

          <button
            type="button"
            aria-label="Close navigation"
            onClick={onClose}
            className="rounded-lg p-2 text-slate-400 hover:bg-[#18233e] lg:hidden"
          >
            <X size={19} />
          </button>
        </div>

        {/* Navigation */}
        <nav className="flex-1 space-y-7 overflow-y-auto px-4 py-7">
          <div>
            <p className="mb-3 px-4 text-[10px] font-semibold uppercase tracking-[0.18em] text-slate-500">
              Workspace
            </p>
            <div className="space-y-1">
              {renderItems(navigationItems)}
            </div>
          </div>

          <div>
            <p className="mb-3 px-4 text-[10px] font-semibold uppercase tracking-[0.18em] text-slate-500">
              Management
            </p>
            <div className="space-y-1">
              {renderItems(managementItems)}
            </div>
          </div>
        </nav>

        {/* Demo status */}
        <div className="shrink-0 border-t border-[#1D2A4D] p-4">
          <div className="rounded-xl border border-cyan-500/20 bg-cyan-500/5 p-4">
            <div className="flex items-center gap-2 text-cyan-300">
              <Zap size={16} />
              <span className="text-xs font-semibold">Sandbox Mode</span>
            </div>

            <p className="mt-2 text-xs leading-5 text-slate-400">
              Demo environment. All financial operations are simulated.
            </p>
          </div>

          <p className="mt-4 text-center text-[10px] text-slate-600">
            PayFlow AI · Demo v1.0
          </p>
        </div>
      </aside>
    </>
  )
}

export default Sidebar
