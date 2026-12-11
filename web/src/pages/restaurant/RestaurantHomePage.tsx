import { useEffect, useMemo, useRef, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import {
  UtensilsCrossed, BookOpen, Tag, Store, Wine, Pill, Package, ShoppingBag, ShieldCheck,
  Check, X, Clock, CreditCard, Banknote, RefreshCw, MessageSquare, Star, Bike
} from 'lucide-react'
import { supabase, getMyProfile, type Profile } from '../../lib/supabase'
import type { Restaurant, Order, Dish } from '../../lib/types'
import { useOrders } from '../../hooks/useOrders'
import MenuEditor from '../../components/restaurant/MenuEditor'
import PromotionsEditor from '../../components/restaurant/PromotionsEditor'
import RestaurantProfileEditor from '../../components/restaurant/RestaurantProfileEditor'
import TiendaOrdersView from '../../components/restaurant/TiendaOrdersView'
import PharmacyChatView from '../../components/restaurant/PharmacyChatView'
import BusinessHistoryReviews from '../../components/restaurant/BusinessHistoryReviews'
import AppLayout from '../../components/layout/AppLayout'

type Tab = 'pedidos' | 'menu' | 'promos' | 'negocio' | 'chat' | 'historial'

const KANBAN_COLS: {
  key: string
  label: string
  statuses: Order['status'][]
  dotColor: string
  borderColor: string
  btnBg: string
  nextStatus?: Order['status']
  nextLabel?: string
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
    statuses: ['ready', 'picked_up'],
    dotColor: '#7C3AED',
    borderColor: '#7C3AED',
    btnBg: '#16A34A',
    nextStatus: 'on_the_way',
    nextLabel: 'Entregar al repartidor',
  },
  {
    key: 'entregados',
    label: 'Entregado',
    statuses: ['on_the_way', 'delivered'],
    dotColor: '#16A34A',
    borderColor: '#16A34A',
    btnBg: '#16A34A',
  },
]

function formatMoney(n: number): string {
  return `$${n.toFixed(2)}`
}

function playOrderBeep() {
  try {
    const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext
    const ctx = new AudioCtx()
    const osc = ctx.createOscillator()
    const gain = ctx.createGain()
    osc.connect(gain)
    gain.connect(ctx.destination)
    osc.frequency.value = 880
    gain.gain.setValueAtTime(0.14, ctx.currentTime)
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.45)
    osc.start()
    osc.stop(ctx.currentTime + 0.45)
  } catch {
    // Silencioso si el navegador bloquea autoplay
  }
}

function relativeMinutes(iso?: string): string {
  if (!iso) return 'Reciente'
  const diffMin = Math.max(0, Math.floor((Date.now() - new Date(iso).getTime()) / 60000))
  if (diffMin < 1) return 'Hace un momento'
  if (diffMin < 60) return `Hace ${diffMin} min`
  const h = Math.floor(diffMin / 60)
  return `Hace ${h} h`
}

function tabFromPath(pathname: string): Tab {
  if (pathname.endsWith('/menu')) return 'menu'
  if (pathname.endsWith('/promociones')) return 'promos'
  if (pathname.endsWith('/historial')) return 'historial'
  if (pathname.endsWith('/negocio')) return 'negocio'
  return 'pedidos'
}

const TAB_PATH: Record<Tab, string> = {
  pedidos: '/restaurant',
  menu: '/restaurant/menu',
  promos: '/restaurant/promociones',
  negocio: '/restaurant/negocio',
  chat: '/restaurant',
  historial: '/restaurant/historial',
}

export default function RestaurantHomePage() {
  const location = useLocation()
  const navigate = useNavigate()

  const [, setProfile] = useState<Profile | null>(null)
  const [restaurant, setRestaurant] = useState<Restaurant | null>(null)
  const [tab, setTab] = useState<Tab>(() => tabFromPath(location.pathname))
  const [loading, setLoading] = useState(true)
  const [toastMsg, setToastMsg] = useState<string | null>(null)
  const [idCheckedMap, setIdCheckedMap] = useState<Record<string, boolean>>({})
  const [pharmacyDishes, setPharmacyDishes] = useState<Dish[]>([])
  const prevPendingRef = useRef<number>(0)

  useEffect(() => {
    setTab(tabFromPath(location.pathname))
  }, [location.pathname])

  function selectTab(next: Tab) {
    setTab(next)
    if (location.pathname !== TAB_PATH[next]) {
      navigate(TAB_PATH[next])
    }
  }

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

  const isLicoreria = restaurant?.business_type === 'licoreria'
  const isFarmacia = restaurant?.business_type === 'farmacia'
  const isTienda = restaurant?.business_type === 'tienda'

  // Cargar inventario para alertas de stock bajo, ubicación en pasillo (Tienda) y recetas (Farmacia)
  useEffect(() => {
    if (!restaurant?.id || (!isFarmacia && !isTienda)) return
    supabase
      .from('dishes')
      .select('id, name, section_name, price, is_available, stock, requires_prescription')
      .eq('restaurant_id', restaurant.id)
      .order('name')
      .then(({ data }) => {
        if (data) setPharmacyDishes(data as Dish[])
      })
  }, [restaurant?.id, isFarmacia, isTienda, tab])

  const lowStockProducts = useMemo(() => {
    if (!isFarmacia) return []
    return pharmacyDishes
      .filter(d => !d.is_available || (typeof d.stock === 'number' && d.stock <= 6))
      .slice(0, 6)
  }, [isFarmacia, pharmacyDishes])

  const prescriptionDishIds = useMemo(() => {
    return new Set(pharmacyDishes.filter(d => d.requires_prescription).map(d => d.id))
  }, [pharmacyDishes])

  async function cycleFarmaciaPrepTime() {
    if (!restaurant) return
    const options = ['10 - 15 min', '15 - 25 min', '25 - 35 min']
    const currentIdx = options.findIndex(opt => opt === restaurant.delivery_time)
    const next = options[(currentIdx + 1) % options.length]
    setRestaurant(r => (r ? { ...r, delivery_time: next } : r))
    const { error } = await supabase
      .from('restaurants')
      .update({ delivery_time: next })
      .eq('id', restaurant.id)
    if (!error) showToast(`Tiempo de preparación actualizado a ${next}`)
  }

  // Notificación sonora + navegador cuando llega un pedido nuevo
  useEffect(() => {
    if (pendingCount > prevPendingRef.current) {
      playOrderBeep()
      if ('Notification' in window && Notification.permission === 'granted') {
        new Notification('Jagoo — Pedido nuevo', {
          body: `Tienes ${pendingCount} pedido${pendingCount > 1 ? 's' : ''} esperando confirmación`,
        })
      }
    }
    prevPendingRef.current = pendingCount
  }, [pendingCount])

  const [togglingOpen, setTogglingOpen] = useState(false)
  const [unreadChatCount, setUnreadChatCount] = useState(0)

  // Aviso sonoro + badge en tiempo real cuando un cliente envía un mensaje al Chat Farmacia
  useEffect(() => {
    if (!restaurant?.id || !isFarmacia) return
    const ch = supabase
      .channel(`pharma-alert-${restaurant.id}`)
      .on(
        'postgres_changes',
        { event: 'INSERT', schema: 'public', table: 'mensajes' },
        async payload => {
          const rec = payload.new as { conversacion_id?: string; autor_id?: string; tipo?: string }
          if (!rec?.conversacion_id || rec.tipo === 'propuesta' || rec.tipo === 'sistema') return
          const { data: u } = await supabase.auth.getUser()
          if (rec.autor_id && rec.autor_id === u.user?.id) return
          const { data: conv } = await supabase
            .from('conversaciones')
            .select('negocio_id')
            .eq('id', rec.conversacion_id)
            .single()
          if (conv?.negocio_id !== restaurant.id) return
          playOrderBeep()
          showToast('💬 Nuevo mensaje de cliente en Chat Farmacia')
          if ('Notification' in window && Notification.permission === 'granted') {
            new Notification('Jagoo Farmacia — Nuevo mensaje', {
              body: 'Un cliente escribió en el Chat Farmacia',
            })
          }
          setUnreadChatCount(c => (tab === 'chat' ? 0 : c + 1))
        }
      )
      .subscribe()
    return () => { supabase.removeChannel(ch) }
  }, [restaurant?.id, isFarmacia, tab])

  // Control manual de disponibilidad (Activo / Desactivado) para todos los negocios
  const isBusinessOpen = Boolean(restaurant?.is_open) && !restaurant?.dry_law_blocked
  const scheduleStatus = {
    isOpen: isBusinessOpen,
    label: restaurant?.dry_law_blocked
      ? 'Bloqueado (ley seca)'
      : isBusinessOpen
        ? 'Activo · recibiendo pedidos'
        : 'Desactivado · cerrado',
  }

  async function toggleBusinessOpen() {
    if (!restaurant || togglingOpen) return
    if (restaurant.dry_law_blocked) {
      showToast('Desactiva el bloqueo de ley seca en Mi negocio para abrir.')
      return
    }
    const next = !restaurant.is_open
    setTogglingOpen(true)
    setRestaurant(r => (r ? { ...r, is_open: next } : r))
    const { error } = await supabase
      .from('restaurants')
      .update({ is_open: next })
      .eq('id', restaurant.id)
    setTogglingOpen(false)
    if (error) {
      setRestaurant(r => (r ? { ...r, is_open: !next } : r))
      showToast('No se pudo cambiar el estado del negocio')
    } else {
      showToast(next ? 'Negocio ACTIVADO · recibiendo pedidos' : 'Negocio DESACTIVADO')
    }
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
    <AppLayout
      role="restaurant"
      userName={businessName}
      businessType={restaurant?.business_type}
      restaurantId={restaurant?.id}
      restaurantName={businessName}
    >
      {/* Barra segmentada de pestañas + interruptor global Activo / Desactivado */}
      <div className="flex flex-wrap items-center justify-between gap-2 mb-5">
        <div className="flex bg-white border border-[#E3E8E4] rounded-2xl p-1 gap-1 overflow-x-auto">
        {([
          ['pedidos', 'Pedidos', isFarmacia || isTienda ? ShoppingBag : UtensilsCrossed],
          ...(isFarmacia ? [['chat', 'Chat clientes', MessageSquare] as const] : []),
          ['menu', isLicoreria || isFarmacia || isTienda ? 'Productos' : 'Menú', isLicoreria ? Wine : isFarmacia ? Pill : isTienda ? Package : BookOpen],
          ['promos', 'Promociones', Tag],
          ['historial', 'Historial y Reseñas', Star],
          ['negocio', 'Mi negocio', Store],
        ] as const).map(([key, label, IconComp]) => {
          const active = tab === key
          return (
            <button
              key={key}
              type="button"
              onClick={() => {
                if (key === 'chat') setUnreadChatCount(0)
                selectTab(key)
              }}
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
              {key === 'chat' && unreadChatCount > 0 && (
                <span className="bg-red-600 text-white text-[11px] font-extrabold px-1.5 py-0.5 rounded-full leading-none animate-pulse">
                  {unreadChatCount}
                </span>
              )}
            </button>
          )
        })}
        </div>

        {/* Interruptor manual Activo / Desactivado (visible en todas las secciones del negocio) */}
        <button
          type="button"
          role="switch"
          aria-checked={isBusinessOpen}
          disabled={togglingOpen}
          onClick={toggleBusinessOpen}
          className={`inline-flex items-center gap-2.5 px-4 py-2.5 rounded-2xl border text-sm font-bold transition shadow-sm shrink-0 ${
            isBusinessOpen
              ? 'bg-[#0B5D2E] text-white border-[#0B5D2E]'
              : 'bg-white text-[#5A5A5A] border-[#D5DBD7]'
          }`}
        >
          <span className={`w-2.5 h-2.5 rounded-full ${isBusinessOpen ? 'bg-[#FFD600]' : 'bg-red-500'}`} />
          <span>{isBusinessOpen ? 'Activo' : 'Desactivado'}</span>
          <span
            className={`relative inline-flex w-10 h-5 rounded-full transition-colors ${
              isBusinessOpen ? 'bg-[#FFD600]' : 'bg-[#C5CBC8]'
            }`}
          >
            <span
              className={`absolute top-0.5 left-0.5 w-4 h-4 rounded-full bg-white transition-transform ${
                isBusinessOpen ? 'translate-x-5' : ''
              }`}
            />
          </span>
        </button>
      </div>

      {/* Contenido por pestaña */}
      {tab === 'pedidos' && isTienda ? (
        <TiendaOrdersView
          businessName={businessName}
          scheduleStatus={scheduleStatus}
          orders={orders}
          ordersLoading={ordersLoading}
          dishes={pharmacyDishes}
          kpis={kpis}
          weeklyBars={weeklyBars}
          onUpdateStatus={updateStatus}
          onGoProductos={() => selectTab('menu')}
          onGoNegocio={toggleBusinessOpen}
          onToast={showToast}
        />
      ) : tab === 'pedidos' ? (
        <div className="space-y-5">
          {/* Hero verde bosque con estado automático por horario (sin botón manual de pausa) */}
          <div className="rounded-2xl p-5 sm:p-6 text-white bg-gradient-to-r from-[#082A1A] to-[#0F5132] flex flex-col sm:flex-row sm:items-center justify-between gap-4 shadow-md">
            <div>
              <h2 className="font-display text-xl sm:text-2xl font-extrabold">
                ¡Buen día, {businessName}!
              </h2>
              <button
                type="button"
                onClick={toggleBusinessOpen}
                className="mt-2.5 inline-flex items-center gap-2 bg-white/15 hover:bg-white/25 transition-colors px-3.5 py-1.5 rounded-full text-xs font-semibold"
              >
                <span
                  className={`w-2.5 h-2.5 rounded-full ${
                    scheduleStatus.isOpen ? 'bg-[#FFD400]' : 'bg-neutral-400'
                  }`}
                />
                <span>{scheduleStatus.label}</span>
              </button>
            </div>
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
              <p className="text-xs text-[#6B7A70] font-medium">
                {isFarmacia ? 'Tiempo de preparación' : 'Tiempo prep.'}
              </p>
              <p className="font-display text-2xl font-extrabold text-[#12251A] mt-1">{kpis.prepTime}</p>
              {isFarmacia ? (
                <button
                  type="button"
                  onClick={cycleFarmaciaPrepTime}
                  className="text-xs font-semibold text-[#0F5132] underline hover:opacity-80 mt-0.5"
                >
                  Cambiar tiempo
                </button>
              ) : (
                <p className="text-xs font-semibold text-[#6B7A70] mt-0.5">Estimado</p>
              )}
            </div>
          </div>

          {/* Gráfica semanal de ventas (+ Stock bajo exclusivo Farmacia) */}
          <div className={isFarmacia ? 'grid grid-cols-1 lg:grid-cols-3 gap-4' : ''}>
            <div className={`bg-white border border-[#E3E8E4] rounded-2xl p-4 sm:p-5 ${isFarmacia ? 'lg:col-span-2 flex flex-col justify-between' : ''}`}>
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
              {isFarmacia && (
                <p className="text-xs text-[#6B7A70] text-center mt-3">
                  {kpis.salesToday > 0
                    ? `Hoy llevas ${formatMoney(kpis.salesToday)} en ventas.`
                    : 'Cuando entregues pedidos, tus ventas aparecerán aquí.'}
                </p>
              )}
            </div>

            {isFarmacia && (
              <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4 sm:p-5 flex flex-col gap-3">
                <h3 className="text-sm font-bold text-[#12251A]">Stock bajo</h3>
                {lowStockProducts.length === 0 ? (
                  <p className="text-xs text-[#6B7A70] my-auto">
                    Todo tu inventario está disponible y con stock suficiente.
                  </p>
                ) : (
                  <div className="space-y-2.5">
                    {lowStockProducts.map(item => (
                      <div key={item.id} className="flex items-center justify-between gap-2 text-xs">
                        <span className="text-[#12251A] font-medium truncate">{item.name}</span>
                        <span className="text-[#B42318] font-bold shrink-0">
                          {!item.is_available
                            ? 'Agotado'
                            : `${item.stock} unid.`}
                        </span>
                      </div>
                    ))}
                  </div>
                )}
                <button
                  type="button"
                  onClick={() => selectTab('menu')}
                  className="mt-auto text-left text-xs font-semibold text-[#0F5132] underline hover:opacity-80"
                >
                  Actualizar inventario
                </button>
              </div>
            )}
          </div>

          {/* Tablero Kanban de 4 columnas: Nuevos → Preparando → Listos para retirar → Entregado */}
          {ordersLoading ? (
            <div className="flex items-center justify-center h-48">
              <RefreshCw size={22} className="animate-spin text-[#0F5132]" />
            </div>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-4 items-start">
              {KANBAN_COLS.map(col => {
                const last24hMs = Date.now() - 24 * 60 * 60 * 1000
                const colOrders = orders
                  .filter(o => {
                    if (!col.statuses.includes(o.status)) return false
                    if (col.key === 'entregados') {
                      return new Date(o.created_at).getTime() >= last24hMs
                    }
                    return true
                  })
                  .slice(0, col.key === 'entregados' ? 20 : 50)
                return (
                  <div key={col.key} className="space-y-3">
                    <h3 className="text-sm font-bold text-[#12251A] flex items-center gap-2">
                      <span className="w-2.5 h-2.5 rounded-full" style={{ backgroundColor: col.dotColor }} />
                      {col.label} ({colOrders.length})
                    </h3>

                    {colOrders.length === 0 ? (
                      <div className="border-2 border-dashed border-[#E3E8E4] rounded-2xl p-6 text-center text-xs text-[#6B7A70]">
                        {col.key === 'entregados' ? 'Sin entregas recientes hoy' : 'Sin pedidos aquí por ahora'}
                      </div>
                    ) : (
                      colOrders.map(order => {
                        const isCash = (order.payment_method ?? 'cash') === 'cash'
                        const hasDriver = Boolean(order.courier_id) || order.status === 'picked_up'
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

                            {/* Estado del repartidor en Listos para retirar */}
                            {col.key === 'listos' && (
                              <div
                                className={`inline-flex items-center gap-1.5 text-[11px] font-bold px-2.5 py-1 rounded-lg ${
                                  hasDriver
                                    ? 'bg-emerald-50 text-emerald-800 border border-emerald-200'
                                    : 'bg-amber-50 text-amber-800 border border-amber-200'
                                }`}
                              >
                                <Bike size={13} />
                                <span>
                                  {hasDriver ? 'Repartidor asignado · listo para entregar' : 'Esperando repartidor…'}
                                </span>
                              </div>
                            )}

                            {/* Sub-estado en columna Entregado */}
                            {col.key === 'entregados' && (
                              <div className="inline-flex items-center gap-1.5 bg-emerald-50 text-emerald-800 border border-emerald-200 text-[11px] font-bold px-2.5 py-1 rounded-lg">
                                <Check size={13} />
                                <span>
                                  {order.status === 'delivered'
                                    ? 'Entregado al cliente'
                                    : 'Entregado al repartidor · En camino'}
                                </span>
                              </div>
                            )}

                            {/* Alerta obligatoria +18 en licorerías */}
                            {(isLicoreria || order.age_check_required) && (
                              <div className="inline-flex items-center gap-1.5 bg-amber-100 text-amber-900 text-[11px] font-bold px-2.5 py-1 rounded-lg">
                                <ShieldCheck size={13} />
                                <span>Alcohol · verificar +18 en la entrega</span>
                              </div>
                            )}

                            {/* Etiqueta Requiere receta en farmacias */}
                            {isFarmacia && (order.prescription_required || order.items?.some(it => prescriptionDishIds.has(it.dish_id))) && (
                              <div className="inline-flex items-center gap-1.5 bg-[#FFF1CC] text-[#7A4B00] text-[11px] font-bold px-2.5 py-1 rounded-full">
                                <span>Requiere receta</span>
                              </div>
                            )}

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

                            {/* Casilla informativa Cédula revisada (+18) antes de entregar */}
                            {col.key === 'listos' && (isLicoreria || order.age_check_required) && (
                              <label className="flex items-center gap-2 bg-amber-50 border border-amber-200 text-amber-900 text-xs font-bold px-2.5 py-2 rounded-xl cursor-pointer">
                                <input
                                  type="checkbox"
                                  checked={Boolean(idCheckedMap[order.id])}
                                  onChange={e =>
                                    setIdCheckedMap(prev => ({ ...prev, [order.id]: e.target.checked }))
                                  }
                                  className="rounded accent-[#0F5132]"
                                />
                                <span>Pedido +18 verificado para entrega</span>
                              </label>
                            )}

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

                              {col.nextStatus && col.nextLabel && (
                                <div className="flex items-center gap-1.5">
                                  {col.key === 'nuevos' && (
                                    <button
                                      type="button"
                                      onClick={async () => {
                                        try {
                                          await updateStatus(order.id, 'cancelled')
                                          showToast('Pedido cancelado')
                                        } catch {
                                          showToast('No se pudo cancelar el pedido')
                                        }
                                      }}
                                      title="Rechazar pedido"
                                      className="px-2.5 py-2 rounded-xl border border-red-200 text-red-600 hover:bg-red-50 text-xs font-bold inline-flex items-center gap-1 transition-colors"
                                    >
                                      <X size={14} />
                                    </button>
                                  )}
                                  <button
                                    type="button"
                                    onClick={async () => {
                                      if (col.key === 'listos' && !hasDriver) {
                                        showToast('Aún no hay repartidor asignado. Cuando un repartidor acepte podrás entregarlo.')
                                        return
                                      }
                                      if (
                                        col.key === 'listos' &&
                                        (isLicoreria || order.age_check_required) &&
                                        !idCheckedMap[order.id]
                                      ) {
                                        showToast('Marca "Pedido +18 verificado" antes de entregar al repartidor')
                                        return
                                      }
                                      try {
                                        await updateStatus(order.id, col.nextStatus!)
                                        showToast(
                                          col.key === 'listos'
                                            ? 'Pedido entregado al repartidor'
                                            : `Pedido movido a ${col.nextLabel!.toLowerCase()}`
                                        )
                                      } catch {
                                        showToast('No se pudo actualizar el estado del pedido')
                                      }
                                    }}
                                    style={{ backgroundColor: col.key === 'listos' && !hasDriver ? '#9CA3AF' : col.btnBg }}
                                    className="px-3.5 py-2 rounded-xl text-white text-xs font-bold inline-flex items-center gap-1.5 hover:brightness-110 transition"
                                  >
                                    <Check size={14} />
                                    {col.nextLabel}
                                  </button>
                                </div>
                              )}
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
      ) : tab === 'chat' && restaurant ? (
        <PharmacyChatView restaurantId={restaurant.id} deliveryFee={Number(restaurant.delivery_fee || 1.5)} />
      ) : tab === 'promos' ? (
        <div className="max-w-3xl">
          {restaurant ? (
            <PromotionsEditor restaurantId={restaurant.id} />
          ) : (
            <p className="text-sm text-[#6B7A70]">Tu cuenta aún no está vinculada a un restaurante.</p>
          )}
        </div>
      ) : tab === 'historial' ? (
        <div className="max-w-4xl">
          {restaurant ? (
            <BusinessHistoryReviews restaurantId={restaurant.id} />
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

      {/* Botón flotante de Chat Farmacia (siempre visible en el panel de farmacia) */}
      {isFarmacia && tab !== 'chat' && (
        <button
          type="button"
          onClick={() => {
            setUnreadChatCount(0)
            setTab('chat')
          }}
          aria-label="Abrir chat con clientes"
          className="fixed right-5 bottom-6 z-40 inline-flex items-center gap-2 px-4 py-3 rounded-full bg-[#0B5D2E] text-white font-bold text-sm shadow-xl hover:brightness-110 transition border-2 border-[#FFD600]"
        >
          <MessageSquare size={18} className="text-[#FFD600]" />
          <span>Chat clientes</span>
          {unreadChatCount > 0 && (
            <span className="px-2 py-0.5 rounded-full bg-red-600 text-white font-extrabold text-xs animate-pulse">
              {unreadChatCount}
            </span>
          )}
        </button>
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
