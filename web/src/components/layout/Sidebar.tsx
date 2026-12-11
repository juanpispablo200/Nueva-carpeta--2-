import { NavLink } from 'react-router-dom'
import { useEffect, useState } from 'react'
import { ShoppingBag, Wine, Pill, Package } from 'lucide-react'
import { NAV } from '../../lib/nav'
import { supabase } from '../../lib/supabase'
import type { UserRole } from '../../lib/supabase'
import type { BusinessType } from '../../lib/types'
import BusinessAdminChatWidget from '../restaurant/BusinessAdminChatWidget'

interface Props {
  role: UserRole
  businessType?: BusinessType
  restaurantId?: string
  restaurantName?: string
  onNavigate?: () => void
}

export default function Sidebar({ role, businessType, restaurantId, restaurantName, onNavigate }: Props) {
  const isLicoreria = role === 'restaurant' && businessType === 'licoreria'
  const isFarmacia = role === 'restaurant' && businessType === 'farmacia'
  const isTienda = role === 'restaurant' && businessType === 'tienda'
  const items = (NAV[role] || []).map(item => {
    if ((isLicoreria || isFarmacia || isTienda) && item.key === 'pedidos') {
      return { ...item, icon: ShoppingBag }
    }
    if (isLicoreria && item.key === 'menu') {
      return { ...item, label: 'Productos', icon: Wine }
    }
    if (isFarmacia && item.key === 'menu') {
      return { ...item, label: 'Productos', icon: Pill }
    }
    if (isTienda && item.key === 'menu') {
      return { ...item, label: 'Productos', icon: Package }
    }
    return item
  })
  const footerLabel =
    role === 'admin'
      ? 'Panel Administrador'
      : businessType === 'licoreria'
      ? 'Panel Licorería'
      : businessType === 'farmacia'
      ? 'Panel Farmacia'
      : businessType === 'tienda'
      ? 'Panel Tienda'
      : 'Panel Restaurante'

  // Badge de pagos pendientes — solo admin, actualizado en tiempo real
  const [pendingPayments, setPendingPayments] = useState(0)

  useEffect(() => {
    if (role !== 'admin') return

    const fetchCount = () => {
      supabase
        .from('payment_proofs')
        .select('id', { count: 'exact', head: true })
        .eq('status', 'pending')
        .then(({ count }) => setPendingPayments(count ?? 0))
    }

    fetchCount()

    const channel = supabase
      .channel('payment_proofs_badge')
      .on(
        'postgres_changes',
        { event: '*', schema: 'public', table: 'payment_proofs' },
        fetchCount
      )
      .subscribe()

    return () => { supabase.removeChannel(channel) }
  }, [role])

  return (
    <aside className="w-[var(--sidebar-w)] h-full bg-[var(--color-sidebar-bg)] text-white flex flex-col border-r border-white/10">
      {/* Logo */}
      <div className="h-[var(--header-h)] px-5 flex items-center border-b border-white/10">
        <div className="w-9 h-9 rounded-xl bg-[var(--color-sidebar-active)] flex items-center justify-center shadow-sm">
          <span className="font-display font-extrabold text-[var(--color-sidebar-active-ink)] text-sm">J</span>
        </div>
        <div className="ml-3">
          <span className="font-display font-bold text-white text-lg leading-none block">Jagoo</span>
          <span className="text-[10px] uppercase tracking-wider text-emerald-200/70 font-semibold">
            {role === 'admin' ? 'Admin' : role === 'restaurant' ? 'Comercio' : 'Operación'}
          </span>
        </div>
      </div>

      {/* Nav items */}
      <nav className="flex-1 py-4 px-3 space-y-1 overflow-y-auto">
        {items.map(({ key, label, icon: Icon, path }) => (
          <NavLink
            key={key}
            to={path}
            end={path === '/admin' || path === '/restaurant'}
            onClick={onNavigate}
            className={({ isActive }) => `
              relative flex items-center gap-3 px-3 py-2.5 rounded-xl transition-all
              focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#FFD600]
              ${isActive
                ? 'bg-[#FFD600]/15 text-[#FFD600] font-bold'
                : 'text-emerald-100/75 hover:bg-[var(--color-sidebar-hover)] hover:text-white font-medium'
              }
            `}
          >
            {({ isActive }) => (
              <>
                {isActive && (
                  <span
                    aria-hidden
                    className="absolute left-0 top-1.5 bottom-1.5 w-[3px] rounded-r-full bg-[#FFD600]"
                  />
                )}
                <Icon size={17} className={isActive ? 'text-[#FFD600]' : ''} />
                <span className="text-sm flex-1">{label}</span>

                {/* Badge de pagos pendientes */}
                {key === 'pagos' && pendingPayments > 0 && (
                  <span className="ml-auto min-w-[20px] h-5 px-1.5 rounded-full bg-red-500 text-white text-xs font-bold flex items-center justify-center">
                    {pendingPayments > 99 ? '99+' : pendingPayments}
                  </span>
                )}
              </>
            )}
          </NavLink>
        ))}
      </nav>

      {/* Soporte Admin en la parte inferior del panel lateral izquierdo */}
      {role === 'restaurant' && restaurantId && (
        <div className="px-3 pb-3 pt-2 border-t border-white/10">
          <BusinessAdminChatWidget
            restaurantId={restaurantId}
            restaurantName={restaurantName || 'Mi local'}
            variant="sidebar"
          />
        </div>
      )}

      {/* Footer */}
      <div className="px-5 py-3.5 border-t border-white/10 text-xs text-emerald-200/60">
        {footerLabel}
      </div>
    </aside>
  )
}
