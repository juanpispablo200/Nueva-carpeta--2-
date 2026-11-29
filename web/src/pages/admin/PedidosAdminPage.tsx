import { useEffect, useMemo, useState, useCallback, useRef } from 'react'
import { useSearchParams } from 'react-router-dom'
import {
  ShoppingBag, Bike, X, ChevronLeft, ChevronRight, RefreshCw,
  SlidersHorizontal, Calendar
} from 'lucide-react'
import { supabase } from '../../lib/supabase'
import type { Order, OrderStatus, Restaurant } from '../../lib/types'
import type { Profile } from '../../lib/types'
import { StatusBadge, EmptyState, Skeleton } from '../../components/ui'
import { STATUS_LABEL } from '../../lib/types'
import AssignCourierModal from '../../components/admin/AssignCourierModal'
import { useToast } from '../../components/common/ToastContext'

const PAGE_SIZE    = 20
const ALL_STATUSES: OrderStatus[] = ['pending','accepted','preparing','ready','on_the_way','delivered','cancelled']
const DEBOUNCE_MS  = 350

interface OrderWithCourier extends Order {
  courier_id:   string | null
  courier_name?: string
}

const STATUS_COLOR: Record<string, string> = {
  pending:    'bg-amber-50  text-amber-700  border-amber-200',
  accepted:   'bg-blue-50   text-blue-700   border-blue-200',
  preparing:  'bg-orange-50 text-orange-700 border-orange-200',
  ready:      'bg-purple-50 text-purple-700 border-purple-200',
  on_the_way: 'bg-cyan-50   text-cyan-700   border-cyan-200',
  delivered:  'bg-emerald-50 text-emerald-700 border-emerald-200',
  cancelled:  'bg-red-50    text-red-700    border-red-200',
}

export default function PedidosAdminPage() {
  const [params, setParams]       = useSearchParams()
  const [orders,       setOrders]       = useState<OrderWithCourier[]>([])
  const [total,        setTotal]        = useState(0)
  const [loading,      setLoading]      = useState(true)
  const [restaurants,  setRestaurants]  = useState<Restaurant[]>([])
  const [couriers,     setCouriers]     = useState<Profile[]>([])
  const [assignOrder,  setAssignOrder]  = useState<OrderWithCourier | null>(null)
  const [searchInput,  setSearchInput]  = useState(params.get('q') ?? '')
  const [showFilters,  setShowFilters]  = useState(false)
  const debounceRef = useRef<ReturnType<typeof setTimeout> | null>(null)
  const toast = useToast()

  const status       = params.get('status')   ?? ''
  const restaurantId = params.get('rest')     ?? ''
  const courierId    = params.get('courier')  ?? ''
  const dateFrom     = params.get('from')     ?? ''
  const dateTo       = params.get('to')       ?? ''
  const search       = params.get('q')        ?? ''
  const page         = parseInt(params.get('page') ?? '0', 10)

  function setFilter(key: string, value: string) {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    next.delete('page')
    setParams(next)
  }
  function clearFilters() { setParams({}); setSearchInput('') }

  const hasFilters = !!(status || restaurantId || courierId || dateFrom || dateTo || search)
  const activeFilterCount = [status, restaurantId, courierId, dateFrom, dateTo, search].filter(Boolean).length

  useEffect(() => {
    Promise.all([
      supabase.from('restaurants').select('id,name').order('name'),
      supabase.from('profiles').select('id,full_name,role,is_active,phone').eq('role','repartidor').order('full_name'),
    ]).then(([restRes, courRes]) => {
      setRestaurants((restRes.data as Restaurant[]) ?? [])
      setCouriers((courRes.data as Profile[]) ?? [])
    })
  }, [])

  const courierById = useMemo(
    () => new Map(couriers.map(c => [c.id, c])),
    [couriers]
  )

  const load = useCallback(async () => {
    setLoading(true)
    let q = supabase
      .from('orders')
      .select('*', { count: 'exact' })
      .order('created_at', { ascending: false })
      .range(page * PAGE_SIZE, (page + 1) * PAGE_SIZE - 1)

    if (status)       q = q.eq('status', status)
    if (restaurantId) q = q.eq('restaurant_id', restaurantId)
    if (courierId)    q = q.eq('courier_id', courierId)
    if (dateFrom)     q = q.gte('created_at', dateFrom)
    if (dateTo)       q = q.lte('created_at', dateTo + 'T23:59:59')
    if (search)       q = q.or(`id.ilike.%${search}%,customer_id.ilike.%${search}%,restaurant_name.ilike.%${search}%`)

    const { data, count } = await q
    setOrders((data as OrderWithCourier[]) ?? [])
    setTotal(count ?? 0)
    setLoading(false)
  }, [status, restaurantId, courierId, dateFrom, dateTo, search, page])

  useEffect(() => { load() }, [load])

  // Sincronización instantánea en tiempo real cuando entra o cambia cualquier pedido
  useEffect(() => {
    const channel = supabase
      .channel('admin-orders-realtime')
      .on(
        'postgres_changes',
        { event: '*', schema: 'public', table: 'orders' },
        () => { load() }
      )
      .subscribe()

    const fallbackInterval = setInterval(() => { load() }, 15000)
    return () => {
      clearInterval(fallbackInterval)
      supabase.removeChannel(channel)
    }
  }, [load])

  const pages = Math.ceil(total / PAGE_SIZE)

  return (
    <div className="animate-in space-y-5">
      {/* ── Header ────────────────────────────────────────────────────────── */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-[var(--color-ink-sub)] mb-0.5">
            Panel Admin
          </p>
          <h1 className="font-display text-2xl font-bold text-[var(--color-ink)]">
            Pedidos
            {total > 0 && (
              <span className="ml-2 text-base font-semibold text-[var(--color-ink-muted)]">({total})</span>
            )}
          </h1>
        </div>
        <div className="flex items-center gap-2">
          <button
            onClick={() => setShowFilters(v => !v)}
            className={`inline-flex items-center gap-2 px-3.5 py-2 rounded-xl text-xs font-semibold border transition-all ${
              showFilters || hasFilters
                ? 'bg-[var(--color-brand-100)] text-[var(--color-brand-700)] border-[var(--color-brand-700)]/30'
                : 'bg-[var(--color-surface)] text-[var(--color-ink-muted)] border-[var(--color-border)] hover:border-[var(--color-brand-700)]'
            }`}
          >
            <SlidersHorizontal size={14} />
            Filtros
            {activeFilterCount > 0 && (
              <span className="bg-[var(--color-brand-700)] text-white px-1.5 py-0.5 rounded-full text-[10px] font-bold">
                {activeFilterCount}
              </span>
            )}
          </button>
          <button
            onClick={() => load()}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-[var(--color-surface)] text-[var(--color-ink-muted)] border border-[var(--color-border)] hover:text-[var(--color-ink)] transition-colors"
          >
            <RefreshCw size={13} />
            Actualizar
          </button>
        </div>
      </div>

      {/* ── Status chips ──────────────────────────────────────────────────── */}
      <div className="flex gap-2 flex-wrap">
        <button
          onClick={() => setFilter('status', '')}
          className={`px-3 py-1 rounded-full text-xs font-semibold border transition-all ${
            !status
              ? 'bg-[var(--color-brand-700)] text-white border-transparent'
              : 'bg-[var(--color-surface)] text-[var(--color-ink-muted)] border-[var(--color-border)] hover:border-[var(--color-brand-700)]'
          }`}
        >
          Todos
        </button>
        {ALL_STATUSES.map(s => (
          <button
            key={s}
            onClick={() => setFilter('status', status === s ? '' : s)}
            className={`px-3 py-1 rounded-full text-xs font-semibold border transition-all ${
              status === s
                ? 'bg-[var(--color-brand-700)] text-white border-transparent'
                : 'bg-[var(--color-surface)] text-[var(--color-ink-muted)] border-[var(--color-border)] hover:border-[var(--color-brand-700)]'
            }`}
          >
            {STATUS_LABEL[s]}
          </button>
        ))}
      </div>

      {/* ── Panel de filtros avanzados (colapsable) ───────────────────────── */}
      {showFilters && (
        <div className="card p-4 space-y-3 border border-[var(--color-brand-700)]/20 animate-in">
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
            <div className="lg:col-span-2">
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                Buscar
              </label>
              <input
                value={searchInput}
                onChange={e => {
                  setSearchInput(e.target.value)
                  if (debounceRef.current) clearTimeout(debounceRef.current)
                  debounceRef.current = setTimeout(() => setFilter('q', e.target.value), DEBOUNCE_MS)
                }}
                placeholder="ID, cliente, restaurante…"
                className="input text-sm w-full"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                Negocio
              </label>
              <select value={restaurantId} onChange={e => setFilter('rest', e.target.value)} className="input text-sm w-full cursor-pointer">
                <option value="">Todos los negocios</option>
                {restaurants.map(r => <option key={r.id} value={r.id}>{r.name}</option>)}
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                Repartidor
              </label>
              <select value={courierId} onChange={e => setFilter('courier', e.target.value)} className="input text-sm w-full cursor-pointer">
                <option value="">Todos</option>
                {couriers.map(c => <option key={c.id} value={c.id}>{c.full_name}</option>)}
              </select>
            </div>
          </div>
          <div className="flex items-center gap-3 flex-wrap">
            <div className="flex items-center gap-2">
              <Calendar size={14} className="text-[var(--color-ink-sub)]" />
              <input type="date" value={dateFrom} onChange={e => setFilter('from', e.target.value)} className="input text-sm w-36 cursor-pointer" />
              <span className="text-xs text-[var(--color-ink-sub)]">—</span>
              <input type="date" value={dateTo}   onChange={e => setFilter('to',   e.target.value)} className="input text-sm w-36 cursor-pointer" />
            </div>
            {hasFilters && (
              <button
                onClick={clearFilters}
                className="inline-flex items-center gap-1.5 text-xs font-medium text-[var(--color-ink-muted)] hover:text-red-600 transition-colors"
              >
                <X size={13} /> Limpiar filtros
              </button>
            )}
            <span className="ml-auto text-xs text-[var(--color-ink-sub)]">
              {total} resultado{total !== 1 ? 's' : ''}
            </span>
          </div>
        </div>
      )}

      {/* ── Tabla ─────────────────────────────────────────────────────────── */}
      <div className="card overflow-hidden">
        {loading ? (
          <div className="p-5 space-y-3">
            {Array(6).fill(0).map((_, i) => <Skeleton key={i} className="h-14 w-full rounded-xl" />)}
          </div>
        ) : orders.length === 0 ? (
          <EmptyState
            icon={<ShoppingBag size={22} />}
            title="Sin pedidos"
            description={hasFilters ? 'Ningún pedido coincide con los filtros.' : 'Aún no hay pedidos registrados.'}
          />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="border-b border-[var(--color-border)] bg-[var(--color-bg)]">
                    {['Pedido', 'Negocio', 'Total', 'Estado', 'Repartidor', 'Fecha', ''].map(h => (
                      <th key={h} className="text-left px-5 py-3.5 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide whitespace-nowrap">
                        {h}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody className="divide-y divide-[var(--color-border)]">
                  {orders.map(o => {
                    const courier   = o.courier_id ? courierById.get(o.courier_id) : undefined
                    const canAssign = !['delivered', 'cancelled'].includes(o.status)
                    const statusCls = STATUS_COLOR[o.status] ?? 'bg-slate-50 text-slate-700 border-slate-200'
                    return (
                      <tr key={o.id} className="hover:bg-[var(--color-bg)] transition-colors group">
                        {/* ID */}
                        <td className="px-5 py-3.5">
                          <span className="font-mono text-xs bg-[var(--color-bg)] border border-[var(--color-border)] px-2 py-1 rounded-lg text-[var(--color-ink-sub)]">
                            #{o.id.slice(0, 8)}
                          </span>
                        </td>
                        {/* Restaurante */}
                        <td className="px-5 py-3.5 font-semibold text-[var(--color-ink)] max-w-[160px] truncate">
                          {o.restaurant_name}
                        </td>
                        {/* Total */}
                        <td className="px-5 py-3.5">
                          <p className="font-bold text-[var(--color-ink)]">${o.total.toFixed(2)}</p>
                          <p className="text-xs text-[var(--color-ink-sub)] mt-0.5">
                            {o.payment_method === 'cash' ? '💵 Efectivo' : '🏦 Transferencia'}
                          </p>
                        </td>
                        {/* Estado */}
                        <td className="px-5 py-3.5">
                          <span className={`inline-flex items-center px-2.5 py-1 rounded-full text-xs font-semibold border ${statusCls}`}>
                            {STATUS_LABEL[o.status as OrderStatus] ?? o.status}
                          </span>
                        </td>
                        {/* Repartidor */}
                        <td className="px-5 py-3.5">
                          {courier ? (
                            <span className="inline-flex items-center gap-1.5 text-xs font-medium text-[var(--color-ink-muted)]">
                              <div className="w-5 h-5 rounded-full bg-[var(--color-brand-100)] text-[var(--color-brand-700)] flex items-center justify-center text-[9px] font-bold shrink-0">
                                {(courier.full_name?.[0] ?? '?').toUpperCase()}
                              </div>
                              {courier.full_name}
                            </span>
                          ) : (
                            <span className="text-xs text-[var(--color-ink-sub)] italic">Sin asignar</span>
                          )}
                        </td>
                        {/* Fecha */}
                        <td className="px-5 py-3.5 text-xs text-[var(--color-ink-muted)] whitespace-nowrap">
                          {new Date(o.created_at).toLocaleDateString('es', { day: '2-digit', month: 'short', year: 'numeric' })}
                        </td>
                        {/* Acción */}
                        <td className="px-5 py-3.5">
                          {canAssign && (
                            <button
                              onClick={() => setAssignOrder(o)}
                              className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-xs font-semibold text-[var(--color-brand-700)] bg-[var(--color-brand-100)] hover:bg-[var(--color-brand-200)] transition-colors opacity-80 group-hover:opacity-100"
                            >
                              <Bike size={12} />
                              {o.courier_id ? 'Reasignar' : 'Asignar'}
                            </button>
                          )}
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>

            {/* Paginación */}
            {pages > 1 && (
              <div className="flex items-center justify-between px-5 py-3.5 border-t border-[var(--color-border)] bg-[var(--color-bg)]">
                <span className="text-xs text-[var(--color-ink-sub)]">
                  {page * PAGE_SIZE + 1}–{Math.min((page + 1) * PAGE_SIZE, total)} de {total}
                </span>
                <div className="flex items-center gap-1">
                  <button
                    disabled={page === 0}
                    onClick={() => setFilter('page', String(page - 1))}
                    className="p-1.5 rounded-lg border border-[var(--color-border)] disabled:opacity-40 hover:bg-[var(--color-border)] transition-colors"
                  >
                    <ChevronLeft size={14} />
                  </button>
                  <span className="px-3 py-1 text-xs text-[var(--color-ink-sub)] font-medium">
                    {page + 1} / {pages}
                  </span>
                  <button
                    disabled={page >= pages - 1}
                    onClick={() => setFilter('page', String(page + 1))}
                    className="p-1.5 rounded-lg border border-[var(--color-border)] disabled:opacity-40 hover:bg-[var(--color-border)] transition-colors"
                  >
                    <ChevronRight size={14} />
                  </button>
                </div>
              </div>
            )}
          </>
        )}
      </div>

      {/* ── Modal asignar ─────────────────────────────────────────────────── */}
      {assignOrder && (
        <AssignCourierModal
          orderId={assignOrder.id}
          currentCourierId={assignOrder.courier_id}
          onClose={() => setAssignOrder(null)}
          onSuccess={(courierId, courierName) => {
            setOrders(prev =>
              prev.map(o => o.id === assignOrder.id ? { ...o, courier_id: courierId } : o)
            )
            toast.success(`Repartidor ${courierName} asignado`)
            setAssignOrder(null)
          }}
        />
      )}
    </div>
  )
}
