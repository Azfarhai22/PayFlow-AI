import { useState } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import Sidebar from './Sidebar'
import Topbar from './Topbar'

const pageTitles: Record<string, string> = {
  '/dashboard': 'Dashboard',
  '/wallets': 'Wallets',
  '/transfers': 'Transfers',
  '/transactions': 'Transaction History',
  '/risk': 'Risk Lens',
  '/insights': 'AI Insights',
  '/settings': 'Settings',
  '/monitoring': 'Monitoring',
}

function DashboardLayout() {
  const [isSidebarOpen, setIsSidebarOpen] = useState(false)
  const location = useLocation()

  const title = pageTitles[location.pathname] ?? 'Dashboard'

  return (
    <div className="min-h-screen bg-[#060913] text-white">
      <Sidebar
        isOpen={isSidebarOpen}
        onClose={() => setIsSidebarOpen(false)}
      />

      <div className="min-h-screen lg:pl-[260px]">
        <Topbar
          title={title}
          onMenuClick={() => setIsSidebarOpen(true)}
        />

        <main className="p-4 sm:p-6 lg:p-8">
          <Outlet />
        </main>
      </div>
    </div>
  )
}

export default DashboardLayout
