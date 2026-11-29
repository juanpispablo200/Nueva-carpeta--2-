import { useState, type ReactNode } from 'react'
import { Menu, LogOut, Bell, ChevronDown } from 'lucide-react'
import Sidebar from './Sidebar'
import { supabase } from '../../lib/supabase'
import { useNavigate } from 'react-router-dom'
import type { UserRole } from '../../lib/supabase'

interface Props {
  role:     UserRole
  userName: string
  children: ReactNode
}

export default function AppLayout({ role, userName, children }: Props) {
  const [sidebarOpen, setSidebarOpen] = useState(false)
  const navigate = useNavigate()

  const handleLogout = async () => {
    await supabase.auth.signOut()
    navigate('/login')
  }

  const initials = userName
    ? userName.split(' ').map(w => w[0]).slice(0, 2).join('').toUpperCase()
    : '?'

  return (
    <div className="h-screen flex overflow-hidden bg-[var(--color-bg)]">
      {/* Sidebar desktop */}
      <div className="hidden md:block">
        <Sidebar role={role} />
      </div>

      {/* Sidebar mobile – overlay */}
      {sidebarOpen && (
        <div className="fixed inset-0 z-40 md:hidden">
          <div
            className="absolute inset-0 bg-black/50 backdrop-blur-sm"
            onClick={() => setSidebarOpen(false)}
            aria-hidden
          />
          <div className="absolute left-0 top-0 bottom-0 w-[var(--sidebar-w)] animate-in">
            <Sidebar role={role} onNavigate={() => setSidebarOpen(false)} />
          </div>
        </div>
      )}

      {/* Main content */}
      <div className="flex-1 flex flex-col overflow-hidden min-w-0">
        {/* Top header bar */}
        <header className="h-[var(--header-h)] bg-[var(--color-surface)] border-b border-[var(--color-border)] flex items-center justify-between px-4 md:px-6 shrink-0 shadow-[0_1px_3px_rgb(0,0,0,0.04)]">
          {/* Left: hamburger (mobile) */}
          <button
            onClick={() => setSidebarOpen(true)}
            aria-label="Abrir menú"
            className="md:hidden w-9 h-9 flex items-center justify-center rounded-lg text-[var(--color-ink-muted)] hover:bg-[var(--color-bg)] transition-colors"
          >
            <Menu size={20} />
          </button>
          <div className="hidden md:block" />

          {/* Right: notifications + user */}
          <div className="flex items-center gap-2">
            <button
              aria-label="Notificaciones"
              className="relative w-9 h-9 flex items-center justify-center rounded-lg text-[var(--color-ink-muted)] hover:bg-[var(--color-bg)] transition-colors"
            >
              <Bell size={18} />
            </button>

            <div className="flex items-center gap-2 pl-2 pr-3 py-1.5 rounded-xl bg-[var(--color-surface-subtle)] border border-[var(--color-border)] hover:border-[var(--color-brand-200)] transition-colors cursor-default">
              <div className="w-7 h-7 rounded-lg bg-[var(--color-brand-700)] flex items-center justify-center text-white font-bold text-xs select-none">
                {initials}
              </div>
              <span className="hidden sm:inline text-sm font-semibold text-[var(--color-ink)] max-w-[120px] truncate">{userName}</span>
              <ChevronDown size={14} className="hidden sm:block text-[var(--color-ink-sub)]" />
            </div>

            <button
              onClick={handleLogout}
              aria-label="Cerrar sesión"
              className="w-9 h-9 flex items-center justify-center rounded-lg text-[var(--color-ink-muted)] hover:bg-red-50 hover:text-red-600 transition-colors"
              title="Cerrar sesión"
            >
              <LogOut size={16} />
            </button>
          </div>
        </header>

        {/* Content */}
        <main className="flex-1 overflow-auto p-4 md:p-6 lg:p-8">
          {children}
        </main>
      </div>
    </div>
  )
}