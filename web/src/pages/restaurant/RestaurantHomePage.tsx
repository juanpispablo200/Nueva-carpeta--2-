import { useEffect, useMemo, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import {
  UtensilsCrossed, BookOpen, Tag, Store, Bell, BellOff, LogOut,
  Check, X, Clock, CreditCard, Banknote, RefreshCw
} from 'lucide-react'
import { supabase, getMyProfile, type Profile } from '../../lib/supabase'
import type { Restaurant, Order } from '../../lib/types'
import { useOrders } from '../../hooks/useOrders'
import MenuEditor from '../../components/restaurant/MenuEditor'
import PromotionsEditor from '../../components/restaurant/PromotionsEditor'
import RestaurantProfileEditor from '../../components/restaurant/RestaurantProfileEditor'
import AppLayout from '../../components/layout/AppLayout'

type Tab = 'pedidos' | 'menu' | 'promos' | 'negocio'

const KANBAN_COLS: {
  key: string
  label: string
  statuses: Order['status'][]
  dotColor: string
  borderColor: string
  btnBg: string
  nextStatus: Order['status']
  nextLabel: string
}[] = [
  {
    key: 'nuevos',
    label: 'Nuevos',
    statuses: ['pending'],
    dotColor: '#F59E0B',
    borderColor: '#F59E0B',
    btnBg: '#0F5132',
    nextStatus: 'preparing',
    nextLabel: 'Aceptar',
  },
  {
    key: 'preparando',
    label: 'Preparando',
    statuses: ['accepted', 'preparing'],
    dotColor: '#2563EB',
    borderColor: '#2563EB',
    btnBg: '#2563EB',
    nextStatus: 'ready',
    nextLabel: 'Marcar listo',
  },
  {
    key: 'listos',
    label: 'Listos para retirar',
    statuses: ['ready', 'picked_up', 'on_the_way'],
    dotColor: '#16A34A',
    borderColor: '#16A34A',
    btnBg: '#16A34A',
    nextStatus: 'delivered',
    nextLabel: 'Entregar',
  },
]

function formatMoney(n: number): string {
  return `$${n.toFixed(2)}`
}

function relativeMinutes(iso?: string): string {
  if (!iso) return 'Reciente'
  const diffMin = Math.max(0, Math.floor((Date.now() - new Date(iso).getTime()) / 60000))
  if (diffMin < 1) return 'Hace un momento'
  if (diffMin < 60) return `Hace ${diffMin} min`
  const h = Math.floor(diffMin / 60)
  return `Hace ${h} h`
}

export default function RestaurantHomePage() {
  const navigate = useNavigate()
  const location = useLocation()

  const [, setProfile] = useState<Profile | null>(null)
  const [restaurant, setRestaurant] = useState<Restaurant | null>(null)
  const [tab, setTab] = useState<Tab>(location.pathname.endsWith('/menu') ? 'menu' : 'pedidos')
  const [loading, setLoading] = useState(true)
  const [notifEnabled, setNotifEnabled] = useState<boolean>(
    () => typeof Notification !== 'undefined' && Notification.permission === 'granted'
  )
  const [toastMsg, setToastMsg] = useState<string | null>(null)

  function showToast(msg: string) {
    setToastMsg(msg)
    window.setTimeout(() => setToastMsg(prev => (prev === msg ? null : prev)), 2400)
  }

  useEffect(() => {
    async function load() {
      const p = await getMyProfile()
      if (!p) {
        setLoading(false)
        return
      }
      setProfile(p)
      const { data } = await supabase.from('restaurants').select('*').eq('owner_id', p.id).single()
      if (data) setRestaurant(data as Restaurant)
      setLoading(false)
    }
    load()
  }, [])

  const { orders, loading: ordersLoading, updateStatus } = useOrders(restaurant?.id ?? null)
  const pendingCount = orders.filter(o => o.status === 'pending').length

  // Notificación cuando llega un pedido nuevo
  useEffect(() => {
    if (notifEnabled && pendingCount > 0 && 'Notification' in window && Notification.permission === 'granted') {
      new Notification('Jagoo — Pedido nuevo', {
        body: `Tienes ${pendingCount} pedido${pendingCount > 1 ? 's' : ''} esperando confirmación`,
      })
    }
  }, [pendingCount, notifEnabled])

  async function toggleOpen() {
    if (!restaurant) return
    const nextOpen = !restaurant.is_open
    const { error } = await supabase.from('restaurants').update({ is_open: nextOpen }).eq('id', restaurant.id)
    if (!error) {
      setRestaurant(r => (r ? { ...r, is_open: nextOpen } : r))
      showToast(nextOpen ? 'Restaurante abierto · recibiendo pedidos' : 'Restaurante pausado')
    }
  }

  async function handleToggleBell() {
    if (!('Notification' in window)) {
      setNotifEnabled(v => !v)
      showToast('Alertas visuales actualizadas')
      return
    }
    if (Notification.permission === 'default') {
      const perm = await Notification.requestPermission()
      if (perm === 'granted') {
        setNotifEnabled(true)
        showToast('Notificaciones de pedidos activadas')
      } else {
        setNotifEnabled(false)
        showToast('Permiso de notificaciones bloqueado en el navegador')
      }
      return
    }
    if (Notification.permission === 'denied') {
      showToast('Activa las notificaciones desde el candado de tu navegador')
      return
    }
    const next = !notifEnabled
    setNotifEnabled(next)
    showToast(next ? 'Notificaciones activadas' : 'Notificaciones silenciadas')
  }

  async function handleLogout() {
    await supabase.auth.signOut()
    navigate('/login', { replace: true })
  }

  // KPIs reales de hoy
  const kpis = useMemo(() => {
    const startOfToday = new Date()
    startOfToday.setHours(0, 0, 0, 0)
    const todayOrders = orders.filter(o => {
      const d = new Date(o.created_at)
      return d >= startOfToday && o.status !== 'cancelled'
    })
    const salesToday = todayOrders.reduce((acc, o) => acc + Number(o.total || 0), 0)
    const avgTicket = todayOrders.length > 0 ? salesToday / todayOrders.length : 0
    return {
      countToday: todayOrders.length,
      salesToday,
      avgTicket,
      prepTime: restaurant?.delivery_time || '15 - 20 min',
    }
  }, [orders, restaurant?.delivery_time])

  // Gráfica real de ventas de los últimos 7 días
  const weeklyBars = useMemo(() => {
    const dayLetters = ['D', 'L', 'M', 'X', 'J', 'V', 'S']
    const today = new Date()
    today.setHours(0, 0, 0, 0)

    const buckets = Array.from({ length: 7 }, (_, idx) => {
      const d = new Date(today)
      d.setDate(today.getDate() - (6 - idx))
      return {
        dateKey: d.toDateString(),
        label: idx === 6 ? 'Hoy' : dayLetters[d.getDay()],
        isToday: idx === 6,
        total: 0,
      }
    })

    orders.forEach(o => {
      if (o.status === 'cancelled') return
      const key = new Date(o.created_at).toDateString()
      const bucket = buckets.find(b => b.dateKey === key)
      if (bucket) bucket.total += Number(o.total || 0)
    })

    const max = Math.max(...buckets.map(b => b.total), 10)
    return buckets.map(b => ({
      ...b,
      heightPct: Math.max(8, Math.round((b.total / max) * 100)),
    }))
  }, [orders])

  if (loading) {
    return (
      <div className="h-screen flex items-center justify-center bg-[#F4F6F3]">
        <div className="skeleton w-64 h-48 rounded-2xl" />
      </div>
    )
  }

  const businessName = restaurant?.name ?? 'Mi Restaurante'

  return (
    <AppLayout role="restaurant" userName={businessName}>
      {/* Cabecera superior con acciones funcionales (campana + salir) */}
      <div className="flex items-center justify-between gap-3 mb-4">
        <div>
          <h1 className="font-display text-xl sm:text-2xl font-extrabold text-[#12251A] leading-tight">
            {businessName}
          </h1>
          <p className="text-xs text-[#6B7A70] font-medium">Panel de Restaurante · Jagoo Comercio</p>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={handleToggleBell}
            title={notifEnabled ? 'Notificaciones activas (clic para silenciar)' : 'Activar notificaciones de pedidos'}
            className={`relative w-10 h-10 rounded-xl border flex items-center justify-center transition-colors ${
              notifEnabled
                ? 'bg-[#0F5132]/10 border-[#0F5132]/30 text-[#0F5132]'
                : 'bg-white border-[#E3E8E4] text-[#6B7A70] hover:text-[#12251A]'
            }`}
          >
            {notifEnabled ? <Bell size={18} /> : <BellOff size={18} />}
            {pendingCount > 0 && (
              <span className="absolute -top-1 -right-1 min-w-[18px] h-[18px] px-1 rounded-full bg-amber-500 text-white text-[10px] font-bold flex items-center justify-center">
                {pendingCount}
              </span>
            )}
          </button>

          <button
            type="button"
            onClick={handleLogout}
            title="Cerrar sesión"
            className="w-10 h-10 rounded-xl border border-[#E3E8E4] bg-white text-[#6B7A70] hover:text-red-600 hover:border-red-200 flex items-center justify-center transition-colors"
          >
            <LogOut size={18} />
          </button>
        </div>
      </div>

      {/* Barra segmentada de 4 pestañas */}
      <div className="flex bg-white border border-[#E3E8E4] rounded-2xl p-1 gap-1 mb-5 overflow-x-auto">
        {([
          ['pedidos', 'Pedidos', UtensilsCrossed],
          ['menu', 'Menú', BookOpen],
          ['promos', 'Promociones', Tag],
          ['negocio', 'Mi negocio', Store],
        ] as const).map(([key, label, IconComp]) => {
          const active = tab === key
          return (
            <button
              key={key}
              type="button"
              onClick={() => setTab(key)}
              className={`flex items-center gap-2 px-4 py-2.5 rounded-xl text-sm font-semibold whitespace-nowrap transition-all ${
                active
                  ? 'bg-[#0F5132] text-white shadow-sm'
                  : 'text-[#6B7A70] hover:text-[#12251A] hover:bg-[#F4F6F3]'
              }`}
            >
              <IconComp size={16} />
              <span>{label}</span>
              {key === 'pedidos' && pendingCount > 0 && (
                <span className="bg-[#FFD400] text-[#082A1A] text-[11px] font-extrabold px-1.5 py-0.5 rounded-full leading-none">
                  {pendingCount}
                </span>
              )}
            </button>
          )
        })}
      </div>

      {/* Contenido por pestaña */}
      {tab === 'pedidos' ? (
        <div className="space-y-5">
          {/* Hero verde bosque con estado Abierto/Cerrado interactivo */}
          <div className="rounded-2xl p-5 sm:p-6 text-white bg-gradient-to-r from-[#082A1A] to-[#0F5132] flex flex-col sm:flex-row sm:items-center justify-between gap-4 shadow-md">
            <div>
              <h2 className="font-display text-xl sm:text-2xl font-extrabold">
                ¡Buen día, {businessName}!
              </h2>
              <button
                type="button"
                onClick={toggleOpen}
                disabled={!restaurant}
                className="mt-2.5 inline-flex items-center gap-2 bg-white/15 hover:bg-white/25 transition-colors px-3.5 py-1.5 rounded-full text-xs font-semibold"
              >
                <span
                  className={`w-2.5 h-2.5 rounded-full ${
                    restaurant?.is_open ? 'bg-[#FFD400]' : 'bg-neutral-400'
                  }`}
                />
                <span>
                  {restaurant?.is_open
                    ? 'Abierto ahora · recibiendo pedidos'
                    : 'Cerrado ahora · clic para abrir'}
                </span>
              </button>
            </div>

            <label className="inline-flex items-center gap-3 cursor-pointer self-start sm:self-center bg-white/10 px-4 py-2.5 rounded-xl">
              <span className="text-xs font-semibold text-white/90">
                {restaurant?.is_open ? 'Abierto' : 'Pausado'}
              </span>
              <input
                type="checkbox"
                checked={restaurant?.is_open ?? false}
                onChange={toggleOpen}
                disabled={!restaurant}
                className="sr-only peer"
              />
              <div className="relative w-11 h-6 bg-white/25 rounded-full peer-checked:bg-[#FFD400] transition-colors after:content-[''] after:absolute after:top-0.5 after:left-0.5 after:bg-[#082A1A] after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:after:translate-x-5" />
            </label>
          </div>

          {/* 4 tarjetas KPI */}
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
            <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4">
              <p className="text-xs text-[#6B7A70] font-medium">Pedidos hoy</p>
              <p className="font-display text-2xl font-extrabold text-[#12251A] mt-1">{kpis.countToday}</p>
              <p className="text-xs font-semibold text-[#16A34A] mt-0.5">
                {pendingCount > 0 ? `${pendingCount} nuevos ahora` : 'Al día'}
              </p>
            </div>
            <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4">
              <p className="text-xs text-[#6B7A70] font-medium">Ventas hoy</p>
              <p className="font-display text-2xl font-extrabold text-[#12251A] mt-1">
                {formatMoney(kpis.salesToday)}
              </p>
              <p className="text-xs font-semibold text-[#16A34A] mt-0.5">USD en vivo</p>
            </div>
            <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4">
              <p className="text-xs text-[#6B7A70] font-medium">Ticket promedio</p>
              <p className="font-display text-2xl font-extrabold text-[#12251A] mt-1">
                {formatMoney(kpis.avgTicket)}
              </p>
              <p className="text-xs font-semibold text-[#6B7A70] mt-0.5">Por pedido</p>
            </div>
            <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4">
              <p className="text-xs text-[#6B7A70] font-medium">Tiempo prep.</p>
              <p className="font-display text-2xl font-extrabold text-[#12251A] mt-1">{kpis.prepTime}</p>
              <p className="text-xs font-semibold text-[#6B7A70] mt-0.5">Estimado</p>
            </div>
          </div>

          {/* Gráfica semanal de ventas */}
          <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4 sm:p-5">
            <div className="flex items-center justify-between mb-3">
              <h3 className="text-sm font-bold text-[#12251A]">Ventas de la semana</h3>
              <span className="text-xs text-[#6B7A70] font-medium">USD</span>
            </div>
            <div className="flex items-end gap-2.5 h-28 pt-2">
              {weeklyBars.map(bar => (
                <div key={bar.dateKey} className="flex-1 h-full flex flex-col justify-end items-center gap-1.5">
                  <div
                    title={`${bar.label}: ${formatMoney(bar.total)}`}
                    style={{ height: `${bar.heightPct}%` }}
                    className={`w-full max-w-[38px] rounded-t-lg transition-all ${
                      bar.isToday ? 'bg-[#FFD400]' : 'bg-[#0F5132]/35'
                    }`}
                  />
                  <span
                    className={`text-[11px] ${
                      bar.isToday ? 'font-bold text-[#0F5132]' : 'text-[#6B7A70]'
                    }`}
                  >
                    {bar.label}
                  </span>
                </div>
              ))}
            </div>
          </div>

          {/* Tablero Kanban de 3 columnas */}
          {ordersLoading ? (
            <div className="flex items-center justify-center h-48">
              <RefreshCw size={22} className="animate-spin text-[#0F5132]" />
            </div>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4 items-start">
              {KANBAN_COLS.map(col => {
                const colOrders = orders.filter(o => col.statuses.includes(o.status))
                return (
                  <div key={col.key} className="space-y-3">
                    <h3 className="text-sm font-bold text-[#12251A] flex items-center gap-2">
                      <span className="w-2.5 h-2.5 rounded-full" style={{ backgroundColor: col.dotColor }} />
                      {col.label} ({colOrders.length})
                    </h3>

                    {colOrders.length === 0 ? (
                      <div className="border-2 border-dashed border-[#E3E8E4] rounded-2xl p-6 text-center text-xs text-[#6B7A70]">
                        Sin pedidos aquí por ahora
                      </div>
                    ) : (
                      colOrders.map(order => {
                        const isCash = (order.payment_method ?? 'cash') === 'cash'
                        return (
                          <div
                            key={order.id}
                            style={{ borderLeftColor: col.borderColor }}
                            className="bg-white border border-[#E3E8E4] border-l-4 rounded-2xl p-4 shadow-sm hover:shadow-md transition-shadow space-y-2.5"
                          >
                            <div className="flex items-center justify-between gap-2">
                              <div className="flex items-center gap-1.5">
                                <span className="font-extrabold text-sm text-[#12251A]">
                                  #{order.id.slice(0, 6).toUpperCase()}
                                </span>
                                {col.key === 'nuevos' && (
                                  <span className="bg-amber-500 text-white text-[10px] font-extrabold px-2 py-0.5 rounded-full animate-pulse">
                                    NUEVO
                                  </span>
                                )}
                              </div>
                              <span className="text-[11px] text-[#6B7A70] flex items-center gap-1">
                                <Clock size={12} />
                                {relativeMinutes(order.created_at)}
                              </span>
                            </div>

                            {/* Productos del pedido */}
                            <div className="text-xs text-[#4B5B51] space-y-1">
                              {order.items && order.items.length > 0 ? (
                                order.items.map(it => (
                                  <div key={it.id} className="flex justify-between gap-2">
                                    <span className="font-medium">
                                      {it.quantity}× {it.dish_name}
                                    </span>
                                  </div>
                                ))
                              ) : (
                                <p className="text-[#6B7A70]">Ver detalle del pedido</p>
                              )}
                            </div>

                            {/* Método de pago + dirección */}
                            <div className="flex items-center gap-2 text-[11px] text-[#6B7A70]">
                              <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-[#F4F6F3] font-semibold text-[#12251A]">
                                {isCash ? <Banknote size={12} /> : <CreditCard size={12} />}
                                {isCash ? 'Efectivo' : 'Transferencia'}
                              </span>
                              {order.delivery_address && (
                                <span className="truncate">{order.delivery_address}</span>
                              )}
                            </div>

                            {/* Total + acciones */}
                            <div className="pt-2 border-t border-[#F0F2F0] flex items-center justify-between gap-2">
                              <span className="font-extrabold text-base text-[#12251A]">
                                {formatMoney(Number(order.total || 0))}
                              </span>

                              <div className="flex items-center gap-1.5">
                                {col.key === 'nuevos' && (
                                  <button
                                    type="button"
                                    onClick={() => {
                                      updateStatus(order.id, 'cancelled')
                                      showToast('Pedido rechazado')
                                    }}
                                    title="Rechazar pedido"
                                    className="px-2.5 py-2 rounded-xl border border-red-200 text-red-600 hover:bg-red-50 text-xs font-bold inline-flex items-center gap-1 transition-colors"
                                  >
                                    <X size={14} />
                                  </button>
                                )}
                                <button
                                  type="button"
                                  onClick={() => {
                                    updateStatus(order.id, col.nextStatus)
                                    showToast(`Pedido movido a ${col.nextLabel.toLowerCase()}`)
                                  }}
                                  style={{ backgroundColor: col.btnBg }}
                                  className="px-3.5 py-2 rounded-xl text-white text-xs font-bold inline-flex items-center gap-1.5 hover:brightness-110 transition"
                                >
                                  <Check size={14} />
                                  {col.nextLabel}
                                </button>
                              </div>
                            </div>
                          </div>
                        )
                      })
                    )}
                  </div>
                )
              })}
            </div>
          )}
        </div>
      ) : tab === 'promos' ? (
        <div className="max-w-3xl">
          {restaurant ? (
            <PromotionsEditor restaurantId={restaurant.id} />
          ) : (
            <p className="text-sm text-[#6B7A70]">Tu cuenta aún no está vinculada a un restaurante.</p>
          )}
        </div>
      ) : tab === 'negocio' ? (
        <div className="max-w-3xl">
          {restaurant ? (
            <RestaurantProfileEditor restaurant={restaurant} onSaved={setRestaurant} />
          ) : (
            <p className="text-sm text-[#6B7A70]">Tu cuenta aún no está vinculada a un restaurante.</p>
          )}
        </div>
      ) : (
        <div className="max-w-3xl">
          {restaurant ? (
            <MenuEditor restaurantId={restaurant.id} />
          ) : (
            <div className="bg-white border border-[#E3E8E4] rounded-2xl p-8 text-center space-y-3">
              <p className="text-4xl">🍽️</p>
              <p className="font-display font-bold text-[#12251A]">Sin restaurante vinculado</p>
              <p className="text-sm text-[#6B7A70]">
                Tu cuenta aún no está vinculada a ningún restaurante. Contacta al administrador para vincular tu local.
              </p>
            </div>
          )}
        </div>
      )}

      {/* Toast flotante */}
      {toastMsg && (
        <div className="fixed left-1/2 bottom-6 -translate-x-1/2 z-50 bg-[#082A1A] text-white px-4 py-2.5 rounded-xl text-xs font-bold shadow-lg">
          {toastMsg}
        </div>
      )}
    </AppLayout>
  )
}
