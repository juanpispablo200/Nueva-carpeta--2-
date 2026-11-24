import { useEffect, useMemo, useState } from 'react'
import { Tag } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import { Skeleton, EmptyState, SectionHeader } from '../../components/ui'
import {
  PromotionForm, PromotionRow, PROMO_STATUS, promoStatus,
  type Promotion, type PromoStatusKey, type PromoValues,
} from '../../components/restaurant/promotions'

interface BizOption { id: string; name: string }

const STATUS_FILTERS: { key: 'todas' | PromoStatusKey; label: string }[] = [
  { key: 'todas', label: 'Todas' },
  { key: 'vigente', label: PROMO_STATUS.vigente.label },
  { key: 'programada', label: PROMO_STATUS.programada.label },
  { key: 'vencida', label: PROMO_STATUS.vencida.label },
  { key: 'apagada', label: PROMO_STATUS.apagada.label },
]

/** Admin: ve y gestiona las promociones de cualquier negocio (la RLS del servidor lo permite solo a admin). */
export default function PromocionesAdminPage() {
  const [promos, setPromos] = useState<Promotion[]>([])
  const [bizs, setBizs] = useState<BizOption[]>([])
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState(false)
  const [bizFilter, setBizFilter] = useState('')
  const [statusFilter, setStatusFilter] = useState<'todas' | PromoStatusKey>('todas')
  const [editing, setEditing] = useState<Promotion | null>(null)
  const [msg, setMsg] = useState<{ type: 'ok' | 'err'; text: string } | null>(null)

  useEffect(() => {
    async function load() {
      const [p, r] = await Promise.all([
        supabase.from('promotions').select('*').order('ends_at', { ascending: false }),
        supabase.from('restaurants').select('id,name').order('name'),
      ])
      if (p.error || r.error) setLoadError(true)
      setPromos((p.data as Promotion[]) ?? [])
      setBizs((r.data as BizOption[]) ?? [])
      setLoading(false)
    }
    load()
  }, [])

  const names = useMemo(() => Object.fromEntries(bizs.map(b => [b.id, b.name])), [bizs])

  const visible = useMemo(() => {
    const now = Date.now()
    return promos.filter(p =>
      (!bizFilter || p.restaurant_id === bizFilter) &&
      (statusFilter === 'todas' || promoStatus(p, now) === statusFilter))
  }, [promos, bizFilter, statusFilter])

  const counts = useMemo(() => {
    const now = Date.now()
    const base = promos.filter(p => !bizFilter || p.restaurant_id === bizFilter)
    const c: Record<string, number> = { todas: base.length, vigente: 0, programada: 0, vencida: 0, apagada: 0 }
    base.forEach(p => { c[promoStatus(p, now)]++ })
    return c
  }, [promos, bizFilter])

  async function update(v: PromoValues): Promise<string | null> {
    if (!editing) return 'Nada que editar.'
    const { data, error } = await supabase.from('promotions').update(v).eq('id', editing.id).select().single()
    if (error || !data) return 'No se pudo guardar. Revisa los datos e intenta de nuevo.'
    setPromos(list => list.map(x => x.id === editing.id ? (data as Promotion) : x))
    setEditing(null)
    setMsg({ type: 'ok', text: 'Promoción actualizada.' })
    return null
  }

  async function toggle(p: Promotion) {
    const { error } = await supabase.from('promotions').update({ is_active: !p.is_active }).eq('id', p.id)
    if (error) { setMsg({ type: 'err', text: 'No se pudo cambiar el estado.' }); return }
    setPromos(list => list.map(x => x.id === p.id ? { ...x, is_active: !x.is_active } : x))
    setMsg({ type: 'ok', text: p.is_active ? 'Promoción apagada.' : 'Promoción activada.' })
  }

  async function remove(p: Promotion) {
    if (!confirm(`¿Eliminar la promoción "${p.title}" de ${names[p.restaurant_id] ?? 'este negocio'}?`)) return
    const { error } = await supabase.from('promotions').delete().eq('id', p.id)
    if (error) { setMsg({ type: 'err', text: 'No se pudo eliminar.' }); return }
    setPromos(list => list.filter(x => x.id !== p.id))
    if (editing?.id === p.id) setEditing(null)
    setMsg({ type: 'ok', text: 'Promoción eliminada.' })
  }

  return (
    <div className="space-y-6">
      <SectionHeader
        title="Promociones"
        description="Promociones de todos los negocios. Cada negocio también puede crear y editar las suyas desde su panel."
      />

      {msg && (
        <div role="status" className={`rounded-lg px-4 py-2 text-sm ${msg.type === 'ok' ? 'bg-emerald-50 text-emerald-800' : 'bg-red-50 text-red-700'}`}>
          {msg.text}
        </div>
      )}
      {loadError && (
        <div role="alert" className="rounded-lg px-4 py-2 text-sm bg-amber-50 text-amber-900">
          No se pudieron cargar las promociones. Si la migración 25 aún no está aplicada en Supabase, ejecútala primero.
        </div>
      )}

      {editing && (
        <div className="space-y-2">
          <p className="text-sm text-[var(--color-ink-muted)]">
            Editando promoción de <strong>{names[editing.restaurant_id] ?? editing.restaurant_id}</strong>. El negocio no se puede cambiar.
          </p>
          <PromotionForm key={editing.id} initial={editing} onSubmit={update} onCancel={() => setEditing(null)} />
        </div>
      )}

      <div className="card p-4 space-y-3">
        <label className="text-xs font-medium block">
          Negocio
          <select
            value={bizFilter}
            onChange={e => setBizFilter(e.target.value)}
            className="input mt-1"
            aria-label="Filtrar por negocio"
          >
            <option value="">Todos los negocios</option>
            {bizs.map(b => <option key={b.id} value={b.id}>{b.name}</option>)}
          </select>
        </label>
        <div role="group" aria-label="Filtrar por estado" className="flex flex-wrap gap-2">
          {STATUS_FILTERS.map(f => {
            const active = statusFilter === f.key
            return (
              <button
                key={f.key}
                type="button"
                aria-pressed={active}
                onClick={() => setStatusFilter(f.key)}
                className={`px-3 py-1.5 rounded-full text-sm font-medium border transition-colors ${
                  active
                    ? 'bg-[var(--color-brand-700)] text-white border-transparent'
                    : 'bg-[var(--color-surface)] text-[var(--color-ink-muted)] border-[var(--color-border)] hover:text-[var(--color-ink)]'
                }`}
              >
                {f.label} <span className="opacity-80">({counts[f.key] ?? 0})</span>
              </button>
            )
          })}
        </div>
      </div>

      {loading ? (
        <Skeleton className="h-24 w-full" />
      ) : visible.length === 0 ? (
        <EmptyState
          icon={<Tag size={20} />}
          title={promos.length === 0 ? 'Sin promociones' : 'Ninguna promoción coincide con el filtro'}
          description={promos.length === 0 ? 'Los negocios las crean desde su pestaña "Promociones".' : 'Cambia el negocio o el estado para ver más.'}
        />
      ) : (
        <ul className="space-y-3">
          {visible.map(p => (
            <PromotionRow
              key={p.id}
              promo={p}
              restaurantName={names[p.restaurant_id] ?? p.restaurant_id}
              onEdit={setEditing}
              onToggle={toggle}
              onDelete={remove}
            />
          ))}
        </ul>
      )}
    </div>
  )
}
