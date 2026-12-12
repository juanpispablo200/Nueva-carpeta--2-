import { useEffect, useRef, useState, type ReactNode } from 'react'
import { Menu, LogOut, Bell, ChevronDown, RefreshCw, ShoppingBag, CreditCard, CheckCircle2, ShieldAlert } from 'lucide-react'
import Sidebar from './Sidebar'
import { supabase } from '../../lib/supabase'
import { useNavigate } from 'react-router-dom'
import type { UserRole } from '../../lib/supabase'
import type { BusinessType } from '../../lib/types'

interface Props {
  role:            UserRole
  userName:        string
  businessType?:   BusinessType
  restaurantId?:   string
  restaurantName?: string
  children:        ReactNode
}

interface AlertOrder {
  id: string
  restaurant_name: string | null
  total: number
  status: string
  payment_status: string | null
  created_at: string
}

interface AdminAlert {
  id: string
  type: string
  order_id: string | null
  title: string
  message: string
  created_at: string
}

export default function AppLayout({ role, userName, businessType, restaurantId, restaurantName, children }: Props) {
  const [sidebarOpen, setSidebarOpen] = useState(false)
  const [bellOpen, setBellOpen] = useState(false)
  const [alerts, setAlerts] = useState<AlertOrder[]>([])
  const [adminAlerts, setAdminAlerts] = useState<AdminAlert[]>([])
  const [loadingAlerts, setLoadingAlerts] = useState(false)
  const [isOnline, setIsOnline] = useState(() => (typeof navigator !== 'undefined' ? navigator.onLine : true))
  const [justReconnected, setJustReconnected] = useState(false)
  const [browserNotif, setBrowserNotif] = useState(
    () => typeof Notification !== 'undefined' && Notification.permission === 'granted'
  )
  const bellRef = useRef<HTMLDivElement>(null)
  const navigate = useNavigate()

  useEffect(() => {
    const onOffline = () => {
      setIsOnline(false)
      setJustReconnected(false)
    }
    const onOnline = () => {
      setIsOnline(true)
      setJustReconnected(true)
      loadAlerts()
      window.setTimeout(() => setJustReconnected(false), 3500)
    }
    window.addEventListener('offline', onOffline)
    window.addEventListener('online', onOnline)
    return () => {
      window.removeEventListener('offline', onOffline)
      window.removeEventListener('online', onOnline)
    }
  }, [])

  async function loadAlerts() {
    setLoadingAlerts(true)
    try {
      const { data } = await supabase
        .from('orders')
        .select('id, restaurant_name, total, status, payment_status, created_at')
        .or('status.eq.pending,payment_status.eq.verifying')
        .order('created_at', { ascending: false })
        .limit(10)
      setAlerts((data as AlertOrder[]) ?? [])

      if (role === 'admin') {
        const { data: pinData } = await supabase
          .from('admin_notifications')
          .select('id, type, order_id, title, message, created_at')
          .eq('is_read', false)
          .order('created_at', { ascending: false })
          .limit(10)
        setAdminAlerts((pinData as AdminAlert[]) ?? [])
      }
    } catch {
      // Mantiene alertas previas si no hay red
    } finally {
      setLoadingAlerts(false)
    }
  }

  async function markAdminAlertRead(alertId: string) {
    setAdminAlerts(prev => prev.filter(a => a.id !== alertId))
    await supabase.from('admin_notifications').update({ is_read: true }).eq('id', alertId)
  }

  useEffect(() => {
    loadAlerts()
    const timer = window.setInterval(loadAlerts, 25000)
    return () => window.clearInterval(timer)
  }, [])

  // Cerrar el menú de notificaciones al hacer clic fuera
  useEffect(() => {
    if (!bellOpen) return
    function onDocClick(e: MouseEvent) {
      if (bellRef.current && !bellRef.current.contains(e.target as Node)) {
        setBellOpen(false)
      }
    }
    document.addEventListener('mousedown', onDocClick)
    return () => document.removeEventListener('mousedown', onDocClick)
  }, [bellOpen])

  async function requestBrowserNotifications() {
    if (!('Notification' in window)) return
    const perm = await Notification.requestPermission()
    setBrowserNotif(perm === 'granted')
  }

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
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:px-3 focus:py-2 focus:rounded-lg focus:bg-[#00AF57] focus:text-white focus:text-xs focus:font-bold"
      >
        Saltar al contenido principal
      </a>

      <div className="hidden md:block">
        <Sidebar
          role={role}
          businessType={businessType}
          restaurantId={restaurantId}
          restaurantName={restaurantName}
        />
      </div>

      {/* Sidebar mobile – overlay */}
      {sidebarOpen && (
        <div role="dialog" aria-modal="true" aria-label="Menú de navegación" className="fixed inset-0 z-40 md:hidden">
          <div
            className="absolute inset-0 bg-black/50 backdrop-blur-sm"
            onClick={() => setSidebarOpen(false)}
            aria-hidden
          />
          <div className="absolute left-0 top-0 bottom-0 w-[var(--sidebar-w)] animate-in">
            <Sidebar
              role={role}
              businessType={businessType}
              restaurantId={restaurantId}
              restaurantName={restaurantName}
              onNavigate={() => setSidebarOpen(false)}
            />
          </div>
        </div>
      )}

      {/* Main content */}
      <div className="flex-1 flex flex-col overflow-hidden min-w-0">
        {/* Top header bar */}
        <header className="h-[var(--header-h)] bg-[var(--color-surface)] border-b border-[var(--color-border)] flex items-center justify-between px-4 md:px-6 shrink-0 shadow-[0_1px_3px_rgb(0,0,0,0.04)]">
          {/* Left: hamburger (mobile) */}
          <button
            type="button"
            onClick={() => setSidebarOpen(true)}
            aria-label="Abrir menú"
            className="md:hidden w-9 h-9 flex items-center justify-center rounded-lg text-[var(--color-ink-muted)] hover:bg-[var(--color-bg)] transition-colors"
          >
            <Menu size={20} />
          </button>
          <div className="hidden md:block" />

          {/* Right: notifications + user */}
          <div className="flex items-center gap-2">
            {/* Campana de notificaciones en vivo */}
            <div ref={bellRef} className="relative">
              <button
                type="button"
                onClick={() => {
                  const next = !bellOpen
                  setBellOpen(next)
                  if (next) loadAlerts()
                }}
                aria-label="Notificaciones"
                aria-expanded={bellOpen}
                aria-haspopup="true"
                title="Notificaciones en vivo"
                className={`relative w-9 h-9 flex items-center justify-center rounded-lg transition-colors ${
                  bellOpen
                    ? 'bg-[#00AF57]/10 text-[#00AF57]'
                    : 'text-[var(--color-ink-muted)] hover:bg-[var(--color-bg)]'
                }`}
              >
                <Bell size={18} />
                {(alerts.length + adminAlerts.length) > 0 && (
                  <span className="absolute -top-0.5 -right-0.5 min-w-[17px] h-[17px] px-1 rounded-full bg-amber-500 text-white text-[10px] font-bold flex items-center justify-center">
                    {alerts.length + adminAlerts.length}
                  </span>
                )}
              </button>

              {bellOpen && (
                <div className="absolute right-0 mt-2 w-80 bg-white border border-[var(--color-border)] rounded-2xl shadow-xl z-50 overflow-hidden">
                  <div className="px-4 py-3 border-b border-[var(--color-border)] flex items-center justify-between">
                    <div>
                      <p className="text-sm font-bold text-[var(--color-ink)]">Notificaciones</p>
                      <p className="text-[11px] text-[var(--color-ink-muted)]">
                        {(alerts.length + adminAlerts.length) > 0
                          ? `${alerts.length + adminAlerts.length} pendiente${alerts.length + adminAlerts.length > 1 ? 's' : ''} de atención`
                          : 'Todo al día'}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={loadAlerts}
                      aria-label="Actualizar alertas"
                      title="Actualizar alertas"
                      className="p-1.5 rounded-lg hover:bg-[var(--color-bg)] text-[var(--color-ink-muted)]"
                    >
                      <RefreshCw size={14} className={loadingAlerts ? 'animate-spin' : ''} />
                    </button>
                  </div>

                  <div className="max-h-72 overflow-y-auto divide-y divide-[var(--color-border)]">
                    {adminAlerts.map(ad => (
                      <button
                        key={ad.id}
                        type="button"
                        onClick={() => {
                          markAdminAlertRead(ad.id)
                          setBellOpen(false)
                          navigate('/admin/pedidos')
                        }}
                        className="w-full px-4 py-3 text-left bg-red-50/70 hover:bg-red-50 flex items-start gap-3 transition-colors"
                      >
                        <div className="w-8 h-8 rounded-lg flex items-center justify-center shrink-0 bg-red-100 text-red-700">
                          <ShieldAlert size={15} />
                        </div>
                        <div className="min-w-0 flex-1">
                          <p className="text-xs font-bold text-red-900 truncate">{ad.title}</p>
                          <p className="text-[11px] text-red-700 leading-snug">{ad.message}</p>
                        </div>
                      </button>
                    ))}
                    {alerts.length === 0 && adminAlerts.length === 0 ? (
                      <div className="p-6 text-center space-y-1.5">
                        <CheckCircle2 size={26} className="mx-auto text-emerald-600/60" />
                        <p className="text-xs font-semibold text-[var(--color-ink)]">Sin alertas pendientes</p>
                        <p className="text-[11px] text-[var(--color-ink-muted)]">
                          Aquí aparecerán nuevos pedidos y comprobantes por revisar.
                        </p>
                      </div>
                    ) : (
                      alerts.map(a => {
                        const isTransferVerify = a.payment_status === 'verifying'
                        const dest = role === 'admin'
                          ? (isTransferVerify ? '/admin/pagos' : '/admin/pedidos')
                          : '/restaurant'
                        return (
                          <button
                            key={a.id}
                            type="button"
                            onClick={() => {
                              setBellOpen(false)
                              navigate(dest)
                            }}
                            className="w-full px-4 py-3 text-left hover:bg-[var(--color-bg)] flex items-start gap-3 transition-colors"
                          >
                            <div className={`w-8 h-8 rounded-lg flex items-center justify-center shrink-0 ${
                              isTransferVerify ? 'bg-blue-50 text-blue-600' : 'bg-amber-50 text-amber-600'
                            }`}>
                              {isTransferVerify ? <CreditCard size={15} /> : <ShoppingBag size={15} />}
                            </div>
                            <div className="min-w-0 flex-1">
                              <p className="text-xs font-bold text-[var(--color-ink)] truncate">
                                {isTransferVerify ? 'Comprobante por verificar' : 'Nuevo pedido pendiente'}
                              </p>
                              <p className="text-[11px] text-[var(--color-ink-muted)] truncate">
                                {a.restaurant_name || 'Negocio'} · #{a.id.slice(0, 6).toUpperCase()} · ${Number(a.total || 0).toFixed(2)}
                              </p>
                            </div>
                          </button>
                        )
                      })
                    )}
                  </div>

                  {!browserNotif && typeof Notification !== 'undefined' && Notification.permission !== 'denied' && (
                    <div className="p-2.5 bg-[#F4F6F3] border-t border-[var(--color-border)]">
                      <button
                        type="button"
                        onClick={requestBrowserNotifications}
                        className="w-full py-2 rounded-xl bg-[#00AF57] hover:bg-[#006B35] text-white text-xs font-bold transition-colors"
                      >
                        Activar alertas en el navegador
                      </button>
                    </div>
                  )}
                </div>
              )}
            </div>

            <div className="flex items-center gap-2 pl-2 pr-3 py-1.5 rounded-xl bg-[var(--color-surface-subtle)] border border-[var(--color-border)] hover:border-[var(--color-brand-200)] transition-colors cursor-default">
              <div className="w-7 h-7 rounded-lg bg-[var(--color-brand-700)] flex items-center justify-center text-white font-bold text-xs select-none">
                {initials}
              </div>
              <span className="hidden sm:inline text-sm font-semibold text-[var(--color-ink)] max-w-[120px] truncate">{userName}</span>
              <ChevronDown size={14} className="hidden sm:block text-[var(--color-ink-sub)]" />
            </div>

            <button
              type="button"
              onClick={handleLogout}
              aria-label="Cerrar sesión"
              className="w-9 h-9 flex items-center justify-center rounded-lg text-[var(--color-ink-muted)] hover:bg-red-50 hover:text-red-600 transition-colors"
              title="Cerrar sesión"
            >
              <LogOut size={16} />
            </button>
          </div>
        </header>

        {/* Banner global de conectividad para redes inestables */}
        {!isOnline && (
          <div role="status" aria-live="assertive" className="bg-amber-500 text-[#006B35] px-4 py-2 text-xs font-bold text-center">
            Sin conexión a internet — reconectando automáticamente apenas vuelva la señal…
          </div>
        )}
        {isOnline && justReconnected && (
          <div role="status" aria-live="polite" className="bg-emerald-600 text-white px-4 py-2 text-xs font-bold text-center">
            ✓ Conexión restablecida · Datos actualizados
          </div>
        )}

        {/* Content */}
        <main id="main-content" className="flex-1 overflow-auto p-4 md:p-6 lg:p-8">
          {children}
        </main>
      </div>
    </div>
  )
}
