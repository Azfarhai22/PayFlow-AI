import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  Menu,
  Bell,
  ChevronDown,
  Search,
  CircleHelp,
  UserRound,
  Settings,
  LogOut,
} from 'lucide-react'
import { clearAuthSession, getStoredUser } from '../lib/authStorage'

interface TopbarProps {
  title: string
  onMenuClick?: () => void
}

function Topbar({ title, onMenuClick }: TopbarProps) {
  const [isProfileOpen, setIsProfileOpen] = useState(false)
  const navigate = useNavigate()
  const user = getStoredUser()
  const displayName = user?.fullName?.trim() || 'PayFlow User'
  const initials = displayName
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase())
    .join('') || 'U'

  const handleLogout = () => {
    clearAuthSession()
    setIsProfileOpen(false)
    navigate('/login', { replace: true })
  }

  const openSettings = () => {
    setIsProfileOpen(false)
    navigate('/settings')
  }

  return (
    <header className="sticky top-0 z-30 flex h-20 items-center justify-between border-b border-[#1D2A4D] bg-[#060913]/90 px-4 backdrop-blur-xl sm:px-8">
      <div className="flex items-center gap-4">
        <button
          type="button"
          onClick={onMenuClick}
          aria-label="Open navigation"
          className="rounded-xl border border-[#293454] bg-[#101A33] p-2.5 text-slate-300 hover:text-white lg:hidden"
        >
          <Menu size={20} />
        </button>
        <div>
          <h1 className="text-lg font-bold text-white sm:text-xl">{title}</h1>
          <p className="hidden text-xs text-slate-500 sm:block">Welcome to your financial workspace</p>
        </div>
      </div>

      <div className="flex items-center gap-2 sm:gap-3">
        <div className="hidden items-center gap-2 rounded-xl border border-[#1D2A4D] bg-[#101A33] px-3 py-2 text-xs text-slate-400 md:flex">
          <Search size={15} /><span>Search</span>
          <kbd className="ml-3 rounded border border-[#293454] px-1.5 py-0.5 text-[10px]">Ctrl K</kbd>
        </div>
        <button type="button" aria-label="Help" className="hidden rounded-xl p-2.5 text-slate-400 transition hover:bg-[#101A33] hover:text-white sm:block">
          <CircleHelp size={19} />
        </button>
        <button type="button" aria-label="Notifications" className="relative rounded-xl border border-[#293454] bg-[#101A33] p-2.5 text-slate-300 transition hover:text-white">
          <Bell size={19} />
          <span className="absolute right-2 top-2 h-2 w-2 rounded-full bg-violet-400 ring-2 ring-[#101A33]" />
        </button>
        <div className="hidden h-8 w-px bg-[#293454] sm:block" />

        <div className="relative">
          <button
            type="button"
            aria-label="Open profile menu"
            aria-haspopup="menu"
            aria-expanded={isProfileOpen}
            onClick={() => setIsProfileOpen((open) => !open)}
            className="flex items-center gap-2 rounded-xl p-1.5 transition hover:bg-[#101A33]"
          >
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-violet-500 to-blue-500 text-sm font-bold text-white">
              {initials}
            </div>
            <div className="hidden text-left sm:block">
              <p className="max-w-28 truncate text-xs font-semibold text-white">{displayName}</p>
              <p className="text-[10px] text-slate-500">Demo Account</p>
            </div>
            <ChevronDown size={15} className="hidden text-slate-500 sm:block" />
          </button>

          {isProfileOpen && (
            <>
              <button type="button" aria-label="Close profile menu" className="fixed inset-0 z-40 cursor-default" onClick={() => setIsProfileOpen(false)} />
              <div role="menu" className="absolute right-0 z-50 mt-2 w-56 overflow-hidden rounded-2xl border border-[#293454] bg-[#10182D] p-2 shadow-2xl shadow-black/40">
                <div className="border-b border-[#293454] px-3 py-3">
                  <p className="truncate text-sm font-semibold text-white">{displayName}</p>
                  <p className="truncate text-xs text-slate-400">{user?.email || 'Signed-in account'}</p>
                </div>
                <button type="button" role="menuitem" onClick={openSettings} className="flex w-full items-center gap-3 rounded-xl px-3 py-3 text-sm text-slate-300 transition hover:bg-white/5 hover:text-white">
                  <Settings size={17} /> Settings
                </button>
                <button type="button" role="menuitem" onClick={handleLogout} className="flex w-full items-center gap-3 rounded-xl px-3 py-3 text-sm text-rose-300 transition hover:bg-rose-500/10">
                  <LogOut size={17} /> Logout
                </button>
              </div>
            </>
          )}
        </div>
      </div>
    </header>
  )
}

export default Topbar
