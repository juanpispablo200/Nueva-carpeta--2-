import { useEffect, useState } from 'react'
import { CheckCircle2, Clock, Download, MessageSquare, ShoppingBag, Star, XCircle } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import { STATUS_LABEL, type OrderStatus } from '../../lib/types'

interface HistoryOrder {
  id: string
  status: string
  total: number
  payment_method: string
  created_at: string
}

interface RatingRow {
  id: string
  order_id: string
  restaurant_stars: number | null
  restaurant_comment: string | null
  created_at: string
}

export default function BusinessHistoryReviews({ restaurantId }: { restaurantId: string }) {
  const [orders, setOrders] = useState<HistoryOrder[]>([])
  const [ratings, setRatings] = useState<RatingRow[]>([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let active = true
    setLoading(true)
    Promise.all([
      supabase
        .from('orders')
        .select('id, status, total, payment_method, created_at')
        .eq('restaurant_id', restaurantId)
        .order('created_at', { ascending: false })
        .limit(80),
      supabase
        .from('ratings')
        .select('id, order_id, restaurant_stars, restaurant_comment, created_at')
        .eq('restaurant_id', restaurantId)
        .order('created_at', { ascending: false })
        .limit(50),
    ]).then(([ordRes, ratRes]) => {
      if (!active) return
      setOrders((ordRes.data as HistoryOrder[]) ?? [])
      setRatings((ratRes.data as RatingRow[]) ?? [])
      setLoading(false)
    })
    return () => { active = false }
  }, [restaurantId])

  const totalOrders = orders.length
  const deliveredOrders = orders.filter(o => o.status === 'delivered').length
  const cancelledOrders = orders.filter(o => o.status === 'cancelled').length
  const validStars = ratings.map(r => r.restaurant_stars).filter((s): s is number => typeof s === 'number' && s > 0)
  const avgRating = validStars.length > 0
    ? (validStars.reduce((a, b) => a + b, 0) / validStars.length).toFixed(1)
    : '—'

  if (loading) {
    return (
      <div className="space-y-4">
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
          {Array(4).fill(0).map((_, i) => <div key={i} className="skeleton h-24 rounded-2xl" />)}
        </div>
        <div className="skeleton h-48 rounded-2xl" />
      </div>
    )
  }

  function exportCsv() {
    if (orders.length === 0) return
    const header = ['Pedido', 'Estado', 'Metodo de Pago', 'Total (USD)', 'Fecha']
    const lines = orders.map(o => [
      `#${o.id.slice(0, 8)}`,
      STATUS_LABEL[o.status as OrderStatus] ?? o.status,
      o.payment_method === 'cash' ? 'Efectivo' : 'Transferencia',
      Number(o.total).toFixed(2),
      new Date(o.created_at).toLocaleString('es'),
    ].map(v => `"${String(v).replace(/"/g, '""')}"`).join(','))
    const csv = '\uFEFF' + [header.join(','), ...lines].join('\r\n')
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `ventas_jagoo_${new Date().toISOString().slice(0, 10)}.csv`
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    URL.revokeObjectURL(url)
  }

  return (
    <div className="space-y-6">
      {/* KPIs resumen */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
        <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4">
          <div className="flex items-center justify-between text-xs text-[#55635B] font-semibold">
            <span>Total pedidos</span>
            <ShoppingBag size={15} className="text-[#00AF57]" />
          </div>
          <p className="font-display text-2xl font-extrabold text-[#12251A] mt-2">{totalOrders}</p>
          <p className="text-[11px] text-[#55635B] mt-0.5">Últimos 80 registros</p>
        </div>

        <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4">
          <div className="flex items-center justify-between text-xs text-[#55635B] font-semibold">
            <span>Entregados</span>
            <CheckCircle2 size={15} className="text-emerald-600" />
          </div>
          <p className="font-display text-2xl font-extrabold text-emerald-700 mt-2">{deliveredOrders}</p>
          <p className="text-[11px] text-emerald-700 mt-0.5">Completados con éxito</p>
        </div>

        <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4">
          <div className="flex items-center justify-between text-xs text-[#55635B] font-semibold">
            <span>Cancelados</span>
            <XCircle size={15} className="text-red-500" />
          </div>
          <p className="font-display text-2xl font-extrabold text-red-600 mt-2">{cancelledOrders}</p>
          <p className="text-[11px] text-[#55635B] mt-0.5">Pedidos cancelados</p>
        </div>

        <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4">
          <div className="flex items-center justify-between text-xs text-[#55635B] font-semibold">
            <span>Calificación</span>
            <Star size={15} className="text-amber-500 fill-amber-400" />
          </div>
          <p className="font-display text-2xl font-extrabold text-[#12251A] mt-2">
            {avgRating} <span className="text-sm font-semibold text-amber-600">★</span>
          </p>
          <p className="text-[11px] text-[#55635B] mt-0.5">{validStars.length} reseña{validStars.length !== 1 ? 's' : ''}</p>
        </div>
      </div>

      {/* Reseñas y comentarios de clientes */}
      <div className="bg-white border border-[#E3E8E4] rounded-2xl p-5">
        <h3 className="font-display font-bold text-base text-[#12251A] flex items-center gap-2 mb-4">
          <MessageSquare size={17} className="text-[#00AF57]" />
          Comentarios y calificaciones de clientes ({ratings.length})
        </h3>
        {ratings.length === 0 ? (
          <p className="text-sm text-[#55635B] py-6 text-center">
            Aún no tienes reseñas de clientes. Cuando un cliente reciba su pedido podrá calificarte y dejar comentarios aquí.
          </p>
        ) : (
          <div className="space-y-3">
            {ratings.map(r => (
              <div key={r.id} className="p-3.5 rounded-xl bg-[#F6FAF7] border border-[#E3E8E4]">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-1">
                    {[1, 2, 3, 4, 5].map(n => (
                      <Star
                        key={n}
                        size={14}
                        className={n <= (r.restaurant_stars ?? 0) ? 'text-amber-500 fill-amber-400' : 'text-gray-300'}
                      />
                    ))}
                    <span className="ml-1.5 text-xs font-bold text-[#12251A]">
                      {r.restaurant_stars ?? 0}/5
                    </span>
                  </div>
                  <span className="text-[11px] text-[#55635B]">
                    Pedido #{r.order_id.slice(0, 8)} · {new Date(r.created_at).toLocaleDateString('es', { day: '2-digit', month: 'short', year: 'numeric' })}
                  </span>
                </div>
                {r.restaurant_comment ? (
                  <p className="text-sm text-[#12251A] mt-2">{r.restaurant_comment}</p>
                ) : (
                  <p className="text-xs italic text-[#55635B] mt-1.5">Calificación sin comentario escrito.</p>
                )}
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Historial de pedidos */}
      <div className="bg-white border border-[#E3E8E4] rounded-2xl overflow-hidden">
        <div className="px-5 py-4 border-b border-[#E3E8E4] flex items-center justify-between gap-3 flex-wrap">
          <div className="flex items-center gap-2">
            <Clock size={17} className="text-[#00AF57]" />
            <h3 className="font-display font-bold text-base text-[#12251A]">Historial de pedidos</h3>
          </div>
          {orders.length > 0 && (
            <button
              type="button"
              onClick={exportCsv}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-[#00AF57] text-white text-xs font-bold hover:brightness-110 transition"
            >
              <Download size={14} className="text-[#FFD600]" />
              Exportar CSV (Excel)
            </button>
          )}
        </div>
        {orders.length === 0 ? (
          <p className="text-sm text-[#55635B] py-8 text-center">Aún no hay pedidos registrados en tu local.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="bg-[#F6FAF7] border-b border-[#E3E8E4] text-left text-xs font-semibold text-[#55635B] uppercase">
                  <th className="px-4 py-3">Pedido</th>
                  <th className="px-4 py-3">Estado</th>
                  <th className="px-4 py-3">Pago</th>
                  <th className="px-4 py-3">Total</th>
                  <th className="px-4 py-3">Fecha</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E3E8E4]">
                {orders.map(o => (
                  <tr key={o.id} className="hover:bg-[#F9FBFA]">
                    <td className="px-4 py-3 font-mono text-xs text-[#12251A]">#{o.id.slice(0, 8)}</td>
                    <td className="px-4 py-3">
                      <span className={`px-2.5 py-0.5 rounded-full text-xs font-semibold ${
                        o.status === 'delivered'
                          ? 'bg-emerald-100 text-emerald-800'
                          : o.status === 'cancelled'
                            ? 'bg-red-100 text-red-700'
                            : 'bg-amber-100 text-amber-800'
                      }`}>
                        {STATUS_LABEL[o.status as OrderStatus] ?? o.status}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-xs text-[#55635B]">
                      {o.payment_method === 'cash' ? 'Efectivo' : 'Transferencia'}
                    </td>
                    <td className="px-4 py-3 font-bold text-[#12251A]">${Number(o.total).toFixed(2)}</td>
                    <td className="px-4 py-3 text-xs text-[#55635B] whitespace-nowrap">
                      {new Date(o.created_at).toLocaleString('es', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' })}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  )
}
