import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Clock, Star, CreditCard, Bike, TrendingUp, ArrowUpRight } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import ReportsPanel from '../../components/admin/ReportsPanel'

interface QuickStats {
  pendingPayments:  number
  avgRating:        number
  activeDrivers:    number
  ordersToday:      number
}

function StatCard({
  icon, label, value, sub, iconBg, onClick,
}: {
  icon: React.ReactNode
  label: string
  value: string | number
  sub?: string
  iconBg: string
  onClick?: () => void
}) {
  return (
    <div
      onClick={onClick}
      className={`card p-5 flex flex-col gap-3 relative overflow-hidden ${onClick ? 'cursor-pointer hover:shadow-[0_4px_20px_rgb(0,0,0,0.1)] transition-shadow' : ''}`}
    >
      <div className="flex items-start justify-between">
        <div className={`w-11 h-11 rounded-2xl flex items-center justify-center shrink-0 ${iconBg}`}>
          {icon}
        </div>
        {onClick && (
          <ArrowUpRight size={16} className="text-[var(--color-ink-sub)] opacity-50" />
        )}
      </div>
      <div>
        <p className="text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1">{label}</p>
        <p className="font-display text-3xl font-bold text-[var(--color-ink)] leading-none">{value}</p>
        {sub && <p className="text-xs text-[var(--color-ink-sub)] mt-1">{sub}</p>}
      </div>
    </div>
  )
}

export default function ResumenPage() {
  const navigate = useNavigate()
  const [quick, setQuick] = useState<QuickStats | null>(null)

  useEffect(() => {
    async function load() {
      const todayStart = new Date(); todayStart.setHours(0,0,0,0)

      const [paymentsRes, ratingsRes, driversRes, ordersRes] = await Promise.all([
        supabase.from('payment_proofs').select('id', { count: 'exact', head: true }).eq('status', 'pending'),
        supabase.from('ratings').select('restaurant_stars').limit(500),
        supabase.from('profiles').select('id', { count: 'exact', head: true }).eq('role', 'repartidor').eq('is_available', true),
        supabase.from('orders').select('id', { count: 'exact', head: true }).gte('created_at', todayStart.toISOString()),
      ])

      const stars = (ratingsRes.data ?? []) as { restaurant_stars: number }[]
      const avg = stars.length > 0
        ? stars.reduce((s, r) => s + r.restaurant_stars, 0) / stars.length
        : 0

      setQuick({
        pendingPayments: paymentsRes.count ?? 0,
        avgRating:       Math.round(avg * 10) / 10,
        activeDrivers:   driversRes.count ?? 0,
        ordersToday:     ordersRes.count ?? 0,
      })
    }
    load()
  }, [])

  return (
    <div className="animate-in space-y-8 max-w-7xl mx-auto">
      {/* Page header */}
      <div className="flex items-center gap-4">
        <div className="w-12 h-12 rounded-2xl bg-[var(--color-brand-700)] flex items-center justify-center shadow-md">
          <TrendingUp size={22} color="#FFD600" />
        </div>
        <div>
          <p className="text-xs font-bold uppercase tracking-widest text-[var(--color-ink-sub)]">Panel de control</p>
          <h1 className="font-display text-2xl font-bold text-[var(--color-ink)]">Resumen general</h1>
        </div>
      </div>

      {/* KPI grid */}
      {!quick ? (
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
          {Array(4).fill(0).map((_, i) => (
            <div key={i} className="card p-5 h-32 skeleton" />
          ))}
        </div>
      ) : (
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
          <StatCard
            icon={<Clock size={20} className="text-amber-600" />}
            label="Pagos pendientes"
            value={quick.pendingPayments}
            sub={quick.pendingPayments === 1 ? '1 pago por revisar' : `${quick.pendingPayments} pagos por revisar`}
            iconBg="bg-amber-100"
            onClick={() => navigate('/admin/pagos')}
          />
          <StatCard
            icon={<Star size={20} className="text-yellow-500" />}
            label="Rating promedio"
            value={quick.avgRating > 0 ? `${quick.avgRating}` : '—'}
            sub={quick.avgRating > 0 ? '★ sobre 5 estrellas' : 'Sin valoraciones aún'}
            iconBg="bg-yellow-100"
            onClick={() => navigate('/admin/calificaciones')}
          />
          <StatCard
            icon={<Bike size={20} className="text-emerald-600" />}
            label="Repartidores activos"
            value={quick.activeDrivers}
            sub="En línea ahora"
            iconBg="bg-emerald-100"
            onClick={() => navigate('/admin/repartidores')}
          />
          <StatCard
            icon={<CreditCard size={20} className="text-blue-600" />}
            label="Pedidos hoy"
            value={quick.ordersToday}
            sub="Desde las 00:00"
            iconBg="bg-blue-100"
            onClick={() => navigate('/admin/pedidos')}
          />
        </div>
      )}

      {/* Reports */}
      <div>
        <h2 className="font-display text-lg font-bold text-[var(--color-ink)] mb-4">Reportes</h2>
        <ReportsPanel />
      </div>
    </div>
  )
}