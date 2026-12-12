import { useMemo, useState } from 'react'
import { Check, RefreshCw } from 'lucide-react'
import type { Dish, Order, OrderStatus, Restaurant } from '../../lib/types'
import BusinessCoverBanner from './BusinessCoverBanner'

interface Props {
  restaurant?: Restaurant | null
  businessName: string
  scheduleStatus: { isOpen: boolean; label: string }
  togglingOpen?: boolean
  orders: Order[]
  ordersLoading: boolean
  dishes: Dish[]
  kpis: {
    countToday: number
    salesToday: number
    avgTicket: number
    prepTime: string
  }
  weeklyBars: {
    dateKey: string
    label: string
    isToday: boolean
    total: number
    heightPct: number
  }[]
  onUpdateStatus: (orderId: string, status: OrderStatus) => void
  onOpenPickupPin?: (order: Order) => void
  onGoProductos: () => void
  onGoNegocio: () => void
  onEditBusiness?: () => void
  onToast: (msg: string) => void
}

type QueueTab = 1 | 2 | 3 | 4

const TAB_LABELS: Record<QueueTab, string> = {
  1: 'Nuevos',
  2: 'Armando',
  3: 'Listos',
  4: 'Entregado',
}

function formatMoney(n: number): string {
  return `$${n.toFixed(2)}`
}

function getOrderStage(status: OrderStatus): QueueTab | null {
  if (status === 'pending') return 1
  if (status === 'accepted' || status === 'preparing') return 2
  if (status === 'ready' || status === 'picked_up') return 3
  if (status === 'on_the_way' || status === 'delivered') return 4
  return null
}

function minutesAgo(iso?: string): number {
  if (!iso) return 0
  return Math.max(0, Math.floor((Date.now() - new Date(iso).getTime()) / 60000))
}

export default function TiendaOrdersView({
  restaurant = null,
  businessName,
  scheduleStatus,
  togglingOpen = false,
  orders,
  ordersLoading,
  dishes,
  kpis,
  weeklyBars,
  onUpdateStatus,
  onOpenPickupPin,
  onGoProductos,
  onGoNegocio,
  onEditBusiness,
  onToast,
}: Props) {
  const [queueTab, setQueueTab] = useState<QueueTab>(1)
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [checkedByOrder, setCheckedByOrder] = useState<Record<string, Record<string, boolean>>>({})

  const dishMap = useMemo(() => {
    const map = new Map<string, Dish>()
    dishes.forEach(d => map.set(d.id, d))
    return map
  }, [dishes])

  const activeByTab = useMemo(() => {
    const grouped: Record<QueueTab, Order[]> = { 1: [], 2: [], 3: [], 4: [] }
    const last24h = Date.now() - 24 * 60 * 60 * 1000
    orders.forEach(o => {
      const stage = getOrderStage(o.status)
      if (!stage) return
      if (stage === 4 && new Date(o.created_at).getTime() < last24h) return
      grouped[stage].push(o)
    })
    return grouped
  }, [orders])

  const currentList = activeByTab[queueTab]
  const selectedOrder =
    currentList.find(o => o.id === selectedId) ?? currentList[0] ?? null

  const pendingCount = activeByTab[1].length

  const lowStockItems = useMemo(() => {
    return dishes
      .filter(d => !d.is_available || (typeof d.stock === 'number' && d.stock <= 10))
      .sort((a, b) => (a.stock ?? -1) - (b.stock ?? -1))
      .slice(0, 6)
  }, [dishes])

  const bestBarTotal = useMemo(
    () => Math.max(...weeklyBars.map(b => b.total), 0),
    [weeklyBars]
  )

  function toggleItemChecked(orderId: string, itemKey: string) {
    setCheckedByOrder(prev => ({
      ...prev,
      [orderId]: {
        ...(prev[orderId] ?? {}),
        [itemKey]: !(prev[orderId]?.[itemKey] ?? false),
      },
    }))
  }

  const selectedItems = selectedOrder?.items ?? []
  const selectedChecked = selectedOrder ? checkedByOrder[selectedOrder.id] ?? {} : {}
  const checkedCount = selectedItems.filter((it, idx) => Boolean(selectedChecked[it.id || String(idx)])).length
  const allPacked = selectedItems.length === 0 || checkedCount === selectedItems.length

  const selectedStage = selectedOrder ? getOrderStage(selectedOrder.status) ?? 1 : 1
  const selectedMins = selectedOrder ? minutesAgo(selectedOrder.created_at) : 0
  const selectedNotes = selectedItems
    .map(i => i.special_instructions?.trim())
    .filter(Boolean)
    .join(' · ')

  return (
    <div className="space-y-5">
      <BusinessCoverBanner
        restaurant={restaurant}
        businessName={businessName}
        scheduleStatus={scheduleStatus}
        togglingOpen={togglingOpen}
        onToggleOpen={onGoNegocio}
        onEditBusiness={onEditBusiness}
      />

      {/* 4 KPIs de tienda */}
      <div className="grid grid-cols-2 lg:grid-cols-4 bg-white border border-[#E3E8E4] rounded-2xl overflow-hidden">
        <div className="p-4 border-b lg:border-b-0 border-r border-[#E3E8E4]">
          <p className="text-xs text-[#6B7A70] font-semibold">Pedidos hoy</p>
          <p className="font-display text-2xl font-extrabold text-[#12251A] mt-1">{kpis.countToday}</p>
          <p className="text-xs font-semibold text-[#16A34A] mt-0.5">
            {pendingCount > 0 ? `${pendingCount} ${pendingCount === 1 ? 'nuevo' : 'nuevos'}` : 'Al día'}
          </p>
        </div>
        <div className="p-4 border-b lg:border-b-0 lg:border-r border-[#E3E8E4]">
          <p className="text-xs text-[#6B7A70] font-semibold">Ventas hoy</p>
          <p className="font-display text-2xl font-extrabold text-[#12251A] mt-1">
            {formatMoney(kpis.salesToday)}
          </p>
          <p className="text-xs text-[#6B7A70] mt-0.5">USD · pedidos de hoy</p>
        </div>
        <div className="p-4 border-r border-[#E3E8E4]">
          <p className="text-xs text-[#6B7A70] font-semibold">Ticket promedio</p>
          <p className="font-display text-2xl font-extrabold text-[#12251A] mt-1">
            {formatMoney(kpis.avgTicket)}
          </p>
          <p className="text-xs text-[#6B7A70] mt-0.5">Por pedido</p>
        </div>
        <div className="p-4">
          <p className="text-xs text-[#6B7A70] font-semibold">Tiempo de armado</p>
          <p className="font-display text-2xl font-extrabold text-[#12251A] mt-1">{kpis.prepTime}</p>
          <p className="text-xs text-[#6B7A70] mt-0.5">Estimado al cliente</p>
        </div>
      </div>

      {/* Área de trabajo Cola + Detalle de armado */}
      {ordersLoading ? (
        <div className="flex items-center justify-center h-48 bg-white border border-[#E3E8E4] rounded-2xl">
          <RefreshCw size={22} className="animate-spin text-[#00AF57]" />
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-[330px_1fr] gap-4 items-start">
          {/* Cola de pedidos */}
          <div className="bg-white border border-[#E3E8E4] rounded-2xl overflow-hidden">
            <div className="flex gap-1 p-2.5 border-b border-[#E3E8E4] overflow-x-auto" role="tablist">
              {([1, 2, 3, 4] as QueueTab[]).map(t => {
                const active = queueTab === t
                const count = activeByTab[t].length
                return (
                  <button
                    key={t}
                    type="button"
                    role="tab"
                    aria-selected={active}
                    onClick={() => {
                      setQueueTab(t)
                      setSelectedId(activeByTab[t][0]?.id ?? null)
                    }}
                    className={`flex-1 py-2 px-2 rounded-xl text-xs font-bold transition-colors flex items-center justify-center gap-1.5 ${
                      active
                        ? 'bg-[#00AF57] text-white'
                        : 'text-[#6B7A70] hover:bg-[#F4F6F3] hover:text-[#12251A]'
                    }`}
                  >
                    <span>{TAB_LABELS[t]}</span>
                    <span
                      className={`px-1.5 py-0.5 rounded-full text-[11px] leading-none ${
                        active
                          ? 'bg-[#FFD400] text-[#006B35]'
                          : 'bg-[#EEF2EF] text-[#12251A]'
                      }`}
                    >
                      {count}
                    </span>
                  </button>
                )
              })}
            </div>

            <div className="divide-y divide-[#E3E8E4]">
              {currentList.length === 0 ? (
                <div className="py-10 px-4 text-center text-xs text-[#6B7A70]">
                  {queueTab === 1
                    ? 'No hay pedidos nuevos'
                    : queueTab === 2
                    ? 'Acepta un pedido para empezar a armarlo'
                    : queueTab === 3
                    ? 'Aún no hay pedidos listos'
                    : 'Sin entregas recientes hoy'}
                </div>
              ) : (
                currentList.map(o => {
                  const isSelected = selectedOrder?.id === o.id
                  const mins = minutesAgo(o.created_at)
                  const isLate = mins > 10 && queueTab === 1
                  const itemCount = o.items?.reduce((acc, it) => acc + it.quantity, 0) ?? 0
                  const payLabel = (o.payment_method ?? 'cash') === 'cash' ? 'Efectivo' : 'Transferencia'
                  return (
                    <button
                      key={o.id}
                      type="button"
                      onClick={() => setSelectedId(o.id)}
                      className={`w-full text-left px-4 py-3.5 flex items-start justify-between gap-3 border-l-[4px] transition-colors ${
                        isSelected
                          ? 'bg-[#0F1A14] text-white border-l-[#FFD600]'
                          : 'border-l-transparent hover:bg-[#F7F7F5]'
                      }`}
                    >
                      <div className="min-w-0">
                        <p className={`font-extrabold text-sm ${isSelected ? 'text-white' : 'text-[#0F1A14]'}`}>
                          #{o.id.slice(0, 6).toUpperCase()}
                        </p>
                        <p className={`text-xs truncate mt-0.5 ${isSelected ? 'text-[#CBD5CE]' : 'text-[#56605B]'}`}>
                          {itemCount > 0 ? `${itemCount} prod.` : 'Ver detalle'} · {payLabel}
                        </p>
                      </div>
                      <div className="text-right shrink-0">
                        <p className={`font-extrabold text-sm ${isSelected ? 'text-[#FFD600]' : 'text-[#0F1A14]'}`}>
                          {formatMoney(Number(o.total || 0))}
                        </p>
                        <p className={`text-[11px] font-semibold mt-0.5 ${isLate ? (isSelected ? 'text-[#FCA5A5]' : 'text-[#C62828]') : (isSelected ? 'text-[#CBD5CE]' : 'text-[#56605B]')}`}>
                          hace {mins} min
                        </p>
                      </div>
                    </button>
                  )
                })
              )}
            </div>
          </div>

          {/* Detalle de armado */}
          <div className="bg-white border border-[#E3E8E4] rounded-2xl overflow-hidden">
            {!selectedOrder ? (
              <div className="py-16 px-6 text-center">
                <p className="font-display font-bold text-base text-[#12251A]">Selecciona un pedido</p>
                <p className="text-xs text-[#6B7A70] mt-1">
                  Aquí verás los productos, la ubicación en pasillo, el checklist de armado y las acciones.
                </p>
              </div>
            ) : (
              <>
                {/* Encabezado del pedido */}
                <div className="px-5 py-4 border-b border-[#E3E8E4] flex items-center gap-3 flex-wrap">
                  <h3 className="font-display text-lg font-extrabold text-[#12251A]">
                    Pedido #{selectedOrder.id.slice(0, 6).toUpperCase()}
                  </h3>
                  <span
                    className={`text-xs font-bold px-2.5 py-1 rounded-full ${
                      selectedStage === 1
                        ? 'bg-[#0F1A14] text-[#FFD600]'
                        : selectedStage === 2
                        ? 'bg-[#0F1A14] text-white'
                        : 'bg-[#00B05A] text-white'
                    }`}
                  >
                    {selectedStage === 1 ? 'Nuevo' : selectedStage === 2 ? 'Armando' : 'Listo para retirar'}
                  </span>
                  <span className="ml-auto text-xs text-[#6B7A70]">
                    Recibido hace {selectedMins} min
                  </span>
                </div>

                {/* Stepper 4 pasos */}
                <div className="px-5 py-3.5 border-b border-[#E3E8E4] flex items-center gap-2 overflow-x-auto">
                  {(['Recibido', 'Armando', 'Listo', 'Entregado'] as const).map((label, idx) => {
                    const stepNum = idx + 1
                    const isDone = stepNum < selectedStage
                    const isCur = stepNum === selectedStage
                    return (
                      <div key={label} className="flex-1 flex items-center gap-2 min-w-0">
                        <span
                          className={`w-6 h-6 rounded-full text-[11px] font-bold flex items-center justify-center shrink-0 border-2 ${
                            isDone || isCur
                              ? 'bg-[#00AF57] border-[#00AF57] text-white'
                              : 'bg-white border-[#E3E8E4] text-[#6B7A70]'
                          }`}
                        >
                          {isDone ? <Check size={12} /> : stepNum}
                        </span>
                        <span
                          className={`text-xs font-semibold truncate ${
                            isDone || isCur ? 'text-[#12251A]' : 'text-[#6B7A70]'
                          }`}
                        >
                          {label}
                        </span>
                        {idx < 3 && (
                          <span
                            className={`flex-1 h-0.5 min-w-[16px] ${
                              isDone ? 'bg-[#00AF57]' : 'bg-[#E3E8E4]'
                            }`}
                          />
                        )}
                      </div>
                    )
                  })}
                </div>

                {/* Tabla de productos + info de entrega */}
                <div className="grid grid-cols-1 xl:grid-cols-[1fr_220px]">
                  <div className="overflow-x-auto">
                    <table className="w-full text-sm">
                      <thead>
                        <tr className="border-b border-[#E3E8E4] text-[11px] uppercase tracking-wider text-[#6B7A70]">
                          {selectedStage === 2 && <th className="py-2.5 pl-4 pr-1 w-9" />}
                          <th className="py-2.5 px-4 text-left font-semibold">Producto</th>
                          <th className="py-2.5 px-3 text-left font-semibold">Ubicación</th>
                          <th className="py-2.5 px-3 text-right font-semibold">Cant.</th>
                          <th className="py-2.5 px-4 text-right font-semibold">Total</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-[#E3E8E4]">
                        {selectedItems.length === 0 ? (
                          <tr>
                            <td colSpan={selectedStage === 2 ? 5 : 4} className="py-6 px-4 text-center text-xs text-[#6B7A70]">
                              Sin detalle de productos registrado.
                            </td>
                          </tr>
                        ) : (
                          selectedItems.map((item, idx) => {
                            const key = item.id || String(idx)
                            const isChecked = Boolean(selectedChecked[key])
                            const dish = dishMap.get(item.dish_id)
                            const aisle = dish?.section_name || 'General'
                            return (
                              <tr key={key} className={isChecked && selectedStage === 2 ? 'bg-[#F8FAF8]' : ''}>
                                {selectedStage === 2 && (
                                  <td className="py-3 pl-4 pr-1">
                                    <input
                                      type="checkbox"
                                      aria-label={`Marcar ${item.dish_name} en la bolsa`}
                                      checked={isChecked}
                                      onChange={() => toggleItemChecked(selectedOrder.id, key)}
                                      className="w-4 h-4 rounded accent-[#00AF57] cursor-pointer"
                                    />
                                  </td>
                                )}
                                <td className="py-3 px-4">
                                  <p
                                    className={`font-semibold text-sm ${
                                      isChecked && selectedStage === 2
                                        ? 'line-through text-[#6B7A70]'
                                        : 'text-[#12251A]'
                                    }`}
                                  >
                                    {item.dish_name}
                                  </p>
                                  <p className="text-xs text-[#6B7A70]">
                                    {formatMoney(Number(item.unit_price || 0))} c/u
                                  </p>
                                </td>
                                <td className="py-3 px-3">
                                  <span className="inline-block text-xs font-semibold bg-[#EEF2EF] text-[#12251A] px-2 py-0.5 rounded-md">
                                    {aisle}
                                  </span>
                                </td>
                                <td className="py-3 px-3 text-right font-semibold text-[#12251A]">
                                  {item.quantity}
                                </td>
                                <td className="py-3 px-4 text-right font-bold text-[#12251A]">
                                  {formatMoney(Number(item.unit_price || 0) * item.quantity)}
                                </td>
                              </tr>
                            )
                          })
                        )}
                      </tbody>
                    </table>
                  </div>

                  {/* Columna de entrega y pago */}
                  <div className="p-4 border-t xl:border-t-0 xl:border-l border-[#E3E8E4] space-y-3 text-xs">
                    <div>
                      <p className="text-[#6B7A70] font-semibold mb-0.5">Entrega</p>
                      <p className="text-[#12251A] font-medium">
                        {selectedOrder.delivery_address || 'Dirección no especificada'}
                      </p>
                    </div>
                    <div>
                      <p className="text-[#6B7A70] font-semibold mb-0.5">Pago</p>
                      <p className="text-[#12251A] font-semibold">
                        {(selectedOrder.payment_method ?? 'cash') === 'cash' ? 'Efectivo' : 'Transferencia'}
                      </p>
                    </div>
                    <div>
                      <p className="text-[#6B7A70] font-semibold mb-0.5">Nota del cliente</p>
                      <p className="text-[#12251A]">{selectedNotes || 'Sin notas'}</p>
                    </div>
                  </div>
                </div>

                {/* Pie: Totales + Botones de acción */}
                <div className="px-5 py-3.5 border-t border-[#E3E8E4] flex items-center gap-5 flex-wrap bg-[#FAFBF9]">
                  <div>
                    <p className="text-[11px] text-[#6B7A70]">Subtotal</p>
                    <p className="text-sm font-bold text-[#12251A]">
                      {formatMoney(Number(selectedOrder.subtotal || 0))}
                    </p>
                  </div>
                  <div>
                    <p className="text-[11px] text-[#6B7A70]">Envío</p>
                    <p className="text-sm font-bold text-[#12251A]">
                      {formatMoney(Number(selectedOrder.delivery_fee || 0))}
                    </p>
                  </div>
                  <div>
                    <p className="text-[11px] text-[#6B7A70]">Total</p>
                    <p className="font-display text-xl font-extrabold text-[#12251A]">
                      {formatMoney(Number(selectedOrder.total || 0))}
                    </p>
                  </div>

                  <div className="ml-auto flex items-center gap-2 flex-wrap">
                    {selectedStage === 1 && (
                      <>
                        <button
                          type="button"
                          onClick={() => {
                            onUpdateStatus(selectedOrder.id, 'cancelled')
                            onToast('Pedido rechazado')
                          }}
                          className="px-4 py-2.5 rounded-xl border border-[#E3E8E4] bg-white text-[#C8362B] hover:bg-red-50 text-xs font-bold transition-colors"
                        >
                          Rechazar
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            onUpdateStatus(selectedOrder.id, 'preparing')
                            setQueueTab(2)
                            setSelectedId(selectedOrder.id)
                            onToast('Pedido aceptado. Ya puedes armarlo.')
                          }}
                          className="px-4 py-2.5 rounded-xl bg-[#00AF57] hover:brightness-110 text-white text-xs font-bold transition"
                        >
                          Aceptar pedido
                        </button>
                      </>
                    )}

                    {selectedStage === 2 && (
                      <>
                        <span className="text-xs font-semibold text-[#6B7A70]">
                          {checkedCount} de {selectedItems.length} en la bolsa
                        </span>
                        <button
                          type="button"
                          disabled={!allPacked}
                          onClick={() => {
                            onUpdateStatus(selectedOrder.id, 'ready')
                            setQueueTab(3)
                            setSelectedId(selectedOrder.id)
                            onToast('Pedido listo. Avisamos al repartidor.')
                          }}
                          className="px-4 py-2.5 rounded-xl bg-[#00AF57] hover:brightness-110 disabled:opacity-40 disabled:cursor-not-allowed text-white text-xs font-bold transition"
                        >
                          Marcar listo
                        </button>
                      </>
                    )}

                    {selectedStage === 3 && (
                      selectedOrder.status === 'picked_up' ? (
                        <span className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-[#00B05A] text-white text-xs font-bold">
                          <Check size={14} />
                          Recogido · En camino habilitado
                        </span>
                      ) : selectedOrder.pickup_pin_locked ? (
                        <span className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-red-100 text-red-800 text-xs font-bold">
                          PIN bloqueado · Admin notificado
                        </span>
                      ) : (
                        <button
                          type="button"
                          onClick={() => {
                            if (!selectedOrder.courier_id) {
                              onToast('Aún no hay repartidor asignado. Espera a que acepte el pedido.')
                              return
                            }
                            if (onOpenPickupPin) {
                              onOpenPickupPin(selectedOrder)
                            }
                          }}
                          className={`px-4 py-2.5 rounded-xl text-xs font-extrabold transition ${
                            selectedOrder.courier_id
                              ? 'bg-[#FFD600] hover:brightness-95 text-[#0F1A14] shadow-sm'
                              : 'bg-neutral-200 text-neutral-600'
                          }`}
                        >
                          Ingresa el PIN del repartidor
                        </button>
                      )
                    )}

                    {selectedStage === 4 && (
                      <span className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-emerald-50 text-emerald-800 text-xs font-bold">
                        <Check size={14} />
                        {selectedOrder.status === 'delivered' ? 'Entregado al cliente' : 'Entregado al repartidor · En camino'}
                      </span>
                    )}
                  </div>
                </div>
              </>
            )}
          </div>
        </div>
      )}

      {/* Gráfica semanal + Reponer pronto */}
      <div className="grid grid-cols-1 lg:grid-cols-[1.4fr_1fr] gap-4">
        <div className="bg-white border border-[#E3E8E4] rounded-2xl p-5">
          <h3 className="text-sm font-bold text-[#12251A]">Ventas de la semana</h3>
          <p className="text-xs text-[#6B7A70] mb-4">Dólares por día</p>
          <div className="flex items-end gap-2.5 h-32 pt-2">
            {weeklyBars.map(bar => {
              const isBest = !bar.isToday && bestBarTotal > 0 && bar.total === bestBarTotal
              return (
                <div key={bar.dateKey} className="flex-1 h-full flex flex-col justify-end items-center gap-1.5">
                  <span className="text-[11px] font-bold text-[#12251A]">
                    ${Math.round(bar.total)}
                  </span>
                  <div
                    title={`${bar.label}: ${formatMoney(bar.total)}`}
                    style={{ height: `${bar.heightPct}%` }}
                    className={`w-full max-w-[42px] rounded-t-md transition-all ${
                      bar.isToday
                        ? 'bg-[#FFD400]'
                        : isBest
                        ? 'bg-[#00AF57]'
                        : 'bg-[#E4F2EA]'
                    }`}
                  />
                  <span
                    className={`text-[11px] ${
                      bar.isToday ? 'font-bold text-[#00AF57]' : 'text-[#6B7A70]'
                    }`}
                  >
                    {bar.label}
                  </span>
                </div>
              )
            })}
          </div>
        </div>

        <div className="bg-white border border-[#E3E8E4] rounded-2xl p-5 flex flex-col">
          <h3 className="text-sm font-bold text-[#12251A]">Reponer pronto</h3>
          <p className="text-xs text-[#6B7A70] mb-3">Productos con poco stock</p>

          {lowStockItems.length === 0 ? (
            <p className="text-xs text-[#6B7A70] my-auto py-4">
              Todo tu inventario está disponible y con stock suficiente.
            </p>
          ) : (
            <div className="divide-y divide-[#E3E8E4]">
              {lowStockItems.map(item => {
                const isCritical = !item.is_available || (typeof item.stock === 'number' && item.stock <= 5)
                return (
                  <div key={item.id} className="py-2.5 flex items-center justify-between gap-3">
                    <div className="min-w-0">
                      <p className="text-xs font-bold text-[#12251A] truncate">{item.name}</p>
                      <p className="text-[11px] text-[#6B7A70] truncate">
                        {item.section_name || 'General'} · {formatMoney(item.price)}
                      </p>
                    </div>
                    <span
                      className={`text-[11px] font-bold px-2.5 py-0.5 rounded-full shrink-0 ${
                        isCritical
                          ? 'bg-[#FCEBE9] text-[#C8362B]'
                          : 'bg-[#FFF5D6] text-[#8A6500]'
                      }`}
                    >
                      {!item.is_available ? 'Agotado' : `${item.stock} uds`}
                    </span>
                  </div>
                )
              })}
            </div>
          )}

          <button
            type="button"
            onClick={onGoProductos}
            className="mt-auto pt-3 text-left text-xs font-semibold text-[#00AF57] underline hover:opacity-80"
          >
            Actualizar precios y stock
          </button>
        </div>
      </div>
    </div>
  )
}
