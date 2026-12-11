/**
 * Piezas compartidas de promociones: las usan la pestaña "Promociones" del negocio
 * y la pantalla "Promociones" del admin. Las reglas de fondo (1 a 70 %, fechas,
 * dueño del negocio) las vuelve a validar el servidor (CHECK + RLS).
 */
import { useState } from 'react'
import { Pencil, Trash2 } from 'lucide-react'
import { Input } from '../ui'

export type PromoType = 'percentage' | 'free_delivery'

export interface Promotion {
  id: string
  restaurant_id: string
  title: string
  promo_type?: PromoType
  discount_percent: number
  min_order?: number
  starts_at: string
  ends_at: string
  is_active: boolean
}

export type PromoStatusKey = 'vigente' | 'programada' | 'vencida' | 'apagada'

export const PROMO_STATUS: Record<PromoStatusKey, { label: string; cls: string }> = {
  vigente:    { label: 'Vigente',    cls: 'bg-emerald-100 text-emerald-800' },
  programada: { label: 'Programada', cls: 'bg-blue-100 text-blue-800' },
  vencida:    { label: 'Vencida',    cls: 'bg-red-100 text-red-800' },
  apagada:    { label: 'Apagada',    cls: 'bg-gray-100 text-gray-700' },
}

/** Una promoción apagada cuenta como "apagada" aunque esté dentro de fechas. */
export function promoStatus(p: Pick<Promotion, 'is_active' | 'starts_at' | 'ends_at'>, now = Date.now()): PromoStatusKey {
  if (!p.is_active) return 'apagada'
  if (now < new Date(p.starts_at).getTime()) return 'programada'
  if (now >= new Date(p.ends_at).getTime()) return 'vencida'
  return 'vigente'
}

export const fmtDate = (iso: string) =>
  new Date(iso).toLocaleString('es-EC', { day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' })

/** yyyy-MM-ddTHH:mm local para <input type="datetime-local"> */
export function toLocalInput(d: Date) {
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`
}

export interface PromoValues {
  title: string
  promo_type?: PromoType
  discount_percent: number
  min_order?: number
  starts_at: string   // ISO
  ends_at: string     // ISO
}

/** Devuelve el mensaje de error o null si los datos son válidos. */
export function validatePromo(
  title: string,
  percent: number,
  startsLocal: string,
  endsLocal: string,
  promoType: PromoType = 'percentage',
  minOrder = 0
): string | null {
  const t = title.trim()
  if (t.length < 3 || t.length > 60) return 'El título debe tener entre 3 y 60 caracteres.'
  if (promoType === 'percentage' && (!Number.isInteger(percent) || percent < 1 || percent > 70)) {
    return 'El descuento debe ser un número entero entre 1 y 70.'
  }
  if (Number.isNaN(minOrder) || minOrder < 0) return 'El monto mínimo debe ser mayor o igual a 0.'
  const s = new Date(startsLocal), e = new Date(endsLocal)
  if (isNaN(s.getTime()) || isNaN(e.getTime()) || e <= s) return 'La fecha de fin debe ser posterior a la de inicio.'
  return null
}

interface FormProps {
  /** Si viene, el formulario edita esa promoción; si no, crea una nueva. */
  initial?: Promotion
  /** Debe devolver un mensaje de error, o null si se guardó bien. */
  onSubmit: (values: PromoValues) => Promise<string | null>
  onCancel?: () => void
}

export function PromotionForm({ initial, onSubmit, onCancel }: FormProps) {
  const now = new Date()
  const [title, setTitle] = useState(initial?.title ?? '')
  const [promoType, setPromoType] = useState<PromoType>(initial?.promo_type ?? 'percentage')
  const [percent, setPercent] = useState(initial?.discount_percent ?? 10)
  const [minOrder, setMinOrder] = useState(initial?.min_order ?? 0)
  const [startsAt, setStartsAt] = useState(toLocalInput(initial ? new Date(initial.starts_at) : now))
  const [endsAt, setEndsAt] = useState(toLocalInput(initial ? new Date(initial.ends_at) : new Date(now.getTime() + 7 * 24 * 3600 * 1000)))
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const editing = !!initial

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    const v = validatePromo(title, percent, startsAt, endsAt, promoType, minOrder)
    if (v) { setError(v); return }
    setError(null)
    setSaving(true)
    const err = await onSubmit({
      title: title.trim(),
      promo_type: promoType,
      discount_percent: promoType === 'free_delivery' ? 1 : percent,
      min_order: Math.max(0, Number(minOrder) || 0),
      starts_at: new Date(startsAt).toISOString(),
      ends_at: new Date(endsAt).toISOString(),
    })
    setSaving(false)
    if (err) { setError(err); return }
    if (!editing) {
      setTitle('')
      setMinOrder(0)
    }
  }

  return (
    <form onSubmit={submit} className="card p-4 space-y-3" aria-label={editing ? 'Editar promoción' : 'Nueva promoción'}>
      <p className="font-semibold text-sm">{editing ? 'Editar promoción' : 'Nueva promoción'}</p>
      {error && <div role="alert" className="rounded-lg px-3 py-2 text-sm bg-red-50 text-red-700">{error}</div>}
      <div className="grid gap-3 sm:grid-cols-2">
        <label className="text-xs font-medium sm:col-span-2">
          Título (lo ve el cliente en el inicio)
          <Input value={title} maxLength={60} onChange={e => setTitle(e.target.value)} placeholder="Ej.: 12% OFF en combos o Envío gratis" required />
        </label>
        <label className="text-xs font-medium">
          Tipo de promoción
          <select
            value={promoType}
            onChange={e => setPromoType(e.target.value as PromoType)}
            className="input mt-1"
          >
            <option value="percentage">Descuento en porcentaje (%)</option>
            <option value="free_delivery">Envío gratis</option>
          </select>
        </label>
        {promoType === 'percentage' ? (
          <label className="text-xs font-medium">
            Descuento (%)
            <Input type="number" min={1} max={70} step={1} value={percent} onChange={e => setPercent(Number(e.target.value))} required />
          </label>
        ) : (
          <div className="flex items-end pb-2 text-xs font-semibold text-emerald-700">
            El envío será $0.00 para el cliente al cumplir el monto mínimo.
          </div>
        )}
        <label className="text-xs font-medium sm:col-span-2">
          Monto mínimo de compra en $ (0 = sin mínimo)
          <Input type="number" min={0} step="0.50" value={minOrder} onChange={e => setMinOrder(Number(e.target.value))} />
        </label>
        <label className="text-xs font-medium">
          Empieza
          <Input type="datetime-local" value={startsAt} onChange={e => setStartsAt(e.target.value)} required />
        </label>
        <label className="text-xs font-medium">
          Termina
          <Input type="datetime-local" value={endsAt} onChange={e => setEndsAt(e.target.value)} required />
        </label>
      </div>
      <div className="flex gap-2">
        <button type="submit" disabled={saving} className="btn-primary disabled:opacity-50">
          {saving ? 'Guardando…' : editing ? 'Guardar cambios' : 'Crear promoción'}
        </button>
        {onCancel && <button type="button" onClick={onCancel} className="btn-ghost">Cancelar</button>}
      </div>
    </form>
  )
}

interface RowProps {
  promo: Promotion
  /** Solo el admin la ve: nombre del negocio dueño de la promoción. */
  restaurantName?: string
  onEdit: (p: Promotion) => void
  onToggle: (p: Promotion) => void
  onDelete: (p: Promotion) => void
}

export function PromotionRow({ promo, restaurantName, onEdit, onToggle, onDelete }: RowProps) {
  const st = PROMO_STATUS[promoStatus(promo)]
  const isFreeDelivery = promo.promo_type === 'free_delivery'
  return (
    <li className="card p-4 flex items-center justify-between gap-3">
      <div className="min-w-0">
        {restaurantName && <p className="text-xs font-medium text-[var(--color-ink-muted)] truncate">{restaurantName}</p>}
        <p className="font-semibold truncate">
          {promo.title}{' '}
          <span className="text-emerald-700">
            {isFreeDelivery ? 'Envío gratis' : `-${promo.discount_percent}%`}
          </span>
          {(promo.min_order ?? 0) > 0 && (
            <span className="text-xs text-[var(--color-ink-muted)] ml-1.5">
              (desde ${Number(promo.min_order).toFixed(2)})
            </span>
          )}
        </p>
        <p className="text-xs text-[var(--color-ink-muted)]">{fmtDate(promo.starts_at)} → {fmtDate(promo.ends_at)}</p>
        <span className={`inline-block mt-1 text-[11px] font-bold px-2 py-0.5 rounded-full ${st.cls}`}>{st.label}</span>
      </div>
      <div className="flex items-center gap-1 shrink-0">
        <button type="button" onClick={() => onEdit(promo)} className="btn-ghost p-2" aria-label={`Editar ${promo.title}`}>
          <Pencil size={16} />
        </button>
        <button type="button" onClick={() => onToggle(promo)} className="btn-ghost text-sm" aria-label={promo.is_active ? `Apagar ${promo.title}` : `Activar ${promo.title}`}>
          {promo.is_active ? 'Apagar' : 'Activar'}
        </button>
        <button type="button" onClick={() => onDelete(promo)} className="btn-ghost p-2 text-red-600" aria-label={`Eliminar ${promo.title}`}>
          <Trash2 size={16} />
        </button>
      </div>
    </li>
  )
}
