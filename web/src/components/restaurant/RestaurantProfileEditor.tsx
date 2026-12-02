import { useRef, useState } from 'react'
import { Store, ImageIcon, Clock, MapPin, Phone, Save, ShieldCheck } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import { uploadPublicImage } from '../../lib/storage'
import { BUSINESS_LABEL, type DaySchedule, type Restaurant } from '../../lib/types'
import { Input, SectionHeader } from '../ui'

interface Props {
  restaurant: Restaurant
  onSaved: (updated: Restaurant) => void
}

export const DEFAULT_SCHEDULE: DaySchedule[] = [
  { day: 'Lunes',     open: '11:00', close: '22:00', enabled: true },
  { day: 'Martes',    open: '11:00', close: '22:00', enabled: true },
  { day: 'Miércoles', open: '11:00', close: '22:00', enabled: true },
  { day: 'Jueves',    open: '11:00', close: '22:00', enabled: true },
  { day: 'Viernes',   open: '11:00', close: '22:00', enabled: true },
  { day: 'Sábado',    open: '11:00', close: '22:00', enabled: true },
  { day: 'Domingo',   open: '11:00', close: '22:00', enabled: true },
]

export function evaluateScheduleOpen(
  hours?: DaySchedule[] | null,
  dryLawBlocked?: boolean | null
): { isOpen: boolean; label: string } {
  if (dryLawBlocked) {
    return { isOpen: false, label: 'Venta de alcohol bloqueada (ley seca)' }
  }
  const list = Array.isArray(hours) && hours.length === 7 ? hours : DEFAULT_SCHEDULE
  const now = new Date()
  const idx = (now.getDay() + 6) % 7 // 0 = Lunes ... 6 = Domingo
  const today = list[idx] ?? list[0]
  if (!today || !today.enabled) {
    return { isOpen: false, label: 'Cerrado hoy · según tu horario' }
  }
  const toMin = (hhmm: string) => {
    const [h, m] = (hhmm || '00:00').split(':').map(Number)
    return (h || 0) * 60 + (m || 0)
  }
  const cur = now.getHours() * 60 + now.getMinutes()
  const openMin = toMin(today.open)
  const closeMin = toMin(today.close)
  const openNow = cur >= openMin && cur < closeMin
  return openNow
    ? { isOpen: true, label: `Abierto ahora · cierra a las ${today.close}` }
    : { isOpen: false, label: `Cerrado ahora · abre a las ${today.open}` }
}

export default function RestaurantProfileEditor({ restaurant, onSaved }: Props) {
  const [name, setName] = useState(restaurant.name)
  const [description, setDescription] = useState(restaurant.description ?? '')
  const [address, setAddress] = useState(restaurant.address ?? 'Loja, Ecuador')
  const [deliveryTime, setDeliveryTime] = useState(restaurant.delivery_time ?? '15 - 20 min')
  const [phone, setPhone] = useState(restaurant.phone ?? '')
  const [dryLawBlocked, setDryLawBlocked] = useState(Boolean(restaurant.dry_law_blocked))
  const isLicoreria = restaurant.business_type === 'licoreria'
  const [schedule, setSchedule] = useState<DaySchedule[]>(
    Array.isArray(restaurant.opening_hours) && restaurant.opening_hours.length === 7
      ? restaurant.opening_hours
      : DEFAULT_SCHEDULE
  )
  const [logoUrl, setLogoUrl] = useState(restaurant.logo_url ?? '')
  const [coverUrl, setCoverUrl] = useState(restaurant.cover_url ?? '')
  const [logoFile, setLogoFile] = useState<File | null>(null)
  const [coverFile, setCoverFile] = useState<File | null>(null)
  const [saving, setSaving] = useState(false)
  const [msg, setMsg] = useState<{ type: 'ok' | 'err'; text: string } | null>(null)

  const logoRef = useRef<HTMLInputElement>(null)
  const coverRef = useRef<HTMLInputElement>(null)

  function updateDay(index: number, patch: Partial<DaySchedule>) {
    setSchedule(prev => prev.map((d, i) => (i === index ? { ...d, ...patch } : d)))
  }

  async function save(e: React.FormEvent) {
    e.preventDefault()
    if (!name.trim()) {
      setMsg({ type: 'err', text: 'El nombre del negocio es obligatorio.' })
      return
    }
    setSaving(true)
    setMsg(null)
    try {
      let nextLogo = logoUrl.trim()
      let nextCover = coverUrl.trim()
      if (logoFile) nextLogo = await uploadPublicImage(`businesses/${restaurant.id}/logo`, logoFile, 512)
      if (coverFile) nextCover = await uploadPublicImage(`businesses/${restaurant.id}/cover`, coverFile, 1200)

      const autoOpen = evaluateScheduleOpen(schedule, dryLawBlocked).isOpen
      const patch = {
        name:            name.trim(),
        description:     description.trim(),
        address:         address.trim() || 'Loja, Ecuador',
        delivery_time:   deliveryTime.trim() || '15 - 20 min',
        phone:           phone.trim() || null,
        opening_hours:   schedule,
        dry_law_blocked: dryLawBlocked,
        is_open:         autoOpen,
        logo_url:        nextLogo,
        cover_url:       nextCover,
      }
      const { error } = await supabase.from('restaurants').update(patch).eq('id', restaurant.id)
      if (error) throw error

      setLogoFile(null)
      setCoverFile(null)
      setLogoUrl(nextLogo)
      setCoverUrl(nextCover)
      onSaved({ ...restaurant, ...patch })
      setMsg({ type: 'ok', text: 'Horario automático y datos del negocio guardados.' })
    } catch (err: unknown) {
      setMsg({ type: 'err', text: err instanceof Error ? err.message : 'No se pudo guardar.' })
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Mi negocio"
        description={`Tipo: ${BUSINESS_LABEL[restaurant.business_type ?? 'restaurante']}${restaurant.permit_number ? ` · Permiso: ${restaurant.permit_number}` : ''} · Apertura y cierre automáticos por horario`}
      />

      {msg && (
        <div role="status" className={`rounded-xl px-4 py-2.5 text-sm font-medium ${msg.type === 'ok' ? 'bg-emerald-50 text-emerald-800 border border-emerald-200' : 'bg-red-50 text-red-700 border border-red-200'}`}>
          {msg.text}
        </div>
      )}

      <form onSubmit={save} className="space-y-4">
        {/* Tarjeta Horario de atención (Lunes a Domingo) */}
        <div className="bg-white border border-[#E3E8E4] rounded-2xl p-5 space-y-3">
          <div className="flex items-center gap-2 text-xs font-bold text-[#6B7A70] mb-1">
            <Clock size={15} />
            <span>Horario de atención (automático)</span>
          </div>

          <div className="space-y-2.5">
            {schedule.map((d, idx) => (
              <div key={d.day} className="grid grid-cols-[88px_1fr_1fr_46px] gap-2.5 items-center">
                <span className="text-sm font-bold text-[#12251A]">{d.day}</span>
                <input
                  type="time"
                  value={d.open}
                  disabled={!d.enabled}
                  onChange={e => updateDay(idx, { open: e.target.value })}
                  className="w-full bg-[#F4F6F3] border border-[#E3E8E4] rounded-xl px-3 py-2 text-sm text-[#12251A] disabled:opacity-40 focus:outline-none focus:ring-2 focus:ring-[#0F5132]/25"
                />
                <input
                  type="time"
                  value={d.close}
                  disabled={!d.enabled}
                  onChange={e => updateDay(idx, { close: e.target.value })}
                  className="w-full bg-[#F4F6F3] border border-[#E3E8E4] rounded-xl px-3 py-2 text-sm text-[#12251A] disabled:opacity-40 focus:outline-none focus:ring-2 focus:ring-[#0F5132]/25"
                />
                <button
                  type="button"
                  onClick={() => updateDay(idx, { enabled: !d.enabled })}
                  aria-label={`${d.day} ${d.enabled ? 'abierto' : 'cerrado'}`}
                  className={`relative w-11 h-6 rounded-full transition-colors ${
                    d.enabled ? 'bg-[#0F5132]' : 'bg-[#9AA8A0]'
                  }`}
                >
                  <span
                    className={`absolute top-0.5 left-0.5 w-5 h-5 rounded-full bg-white transition-transform ${
                      d.enabled ? 'translate-x-5' : ''
                    }`}
                  />
                </button>
              </div>
            ))}
          </div>
        </div>

        {/* Dirección, Teléfono y Tiempo de preparación */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4">
            <label className="flex items-center gap-1.5 text-xs font-bold text-[#6B7A70] mb-2">
              <MapPin size={14} /> Dirección
            </label>
            <input
              value={address}
              onChange={e => setAddress(e.target.value)}
              placeholder="Loja, Ecuador"
              className="w-full bg-[#F4F6F3] border border-[#E3E8E4] rounded-xl px-3 py-2.5 text-sm text-[#12251A]"
            />
          </div>

          <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4">
            <label className="flex items-center gap-1.5 text-xs font-bold text-[#6B7A70] mb-2">
              <Phone size={14} />{' '}
              {restaurant.business_type === 'farmacia'
                ? 'Teléfono de la farmacia'
                : restaurant.business_type === 'tienda'
                ? 'Teléfono de la tienda'
                : 'Teléfono del restaurante'}
            </label>
            <input
              type="tel"
              value={phone}
              onChange={e => setPhone(e.target.value)}
              placeholder="09XXXXXXXX"
              className="w-full bg-[#F4F6F3] border border-[#E3E8E4] rounded-xl px-3 py-2.5 text-sm text-[#12251A]"
            />
          </div>

          <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4">
            <label className="flex items-center gap-1.5 text-xs font-bold text-[#6B7A70] mb-2">
              <Clock size={14} /> Tiempo de preparación
            </label>
            <input
              value={deliveryTime}
              onChange={e => setDeliveryTime(e.target.value)}
              placeholder="15 - 20 min"
              className="w-full bg-[#F4F6F3] border border-[#E3E8E4] rounded-xl px-3 py-2.5 text-sm text-[#12251A]"
            />
          </div>

          <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4">
            <label className="flex items-center gap-1.5 text-xs font-bold text-[#6B7A70] mb-2">
              <Store size={14} /> Nombre visible
            </label>
            <Input value={name} onChange={e => setName(e.target.value)} required />
          </div>
        </div>

        {/* Bloqueo de Ley Seca y aviso legal +18 (exclusivo Licorería) */}
        {isLicoreria && (
          <div className="space-y-3">
            <div className="bg-white border border-[#E3E8E4] rounded-2xl p-4 flex items-center justify-between gap-4">
              <div>
                <p className="text-sm font-bold text-[#12251A]">Bloquear venta de alcohol</p>
                <p className="text-xs text-[#6B7A70] mt-0.5">
                  Actívalo en ley seca o fechas restringidas para pausar pedidos automáticamente.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setDryLawBlocked(v => !v)}
                aria-label="Bloquear venta de alcohol"
                className={`relative w-11 h-6 rounded-full shrink-0 transition-colors ${
                  dryLawBlocked ? 'bg-red-600' : 'bg-[#9AA8A0]'
                }`}
              >
                <span
                  className={`absolute top-0.5 left-0.5 w-5 h-5 rounded-full bg-white transition-transform ${
                    dryLawBlocked ? 'translate-x-5' : ''
                  }`}
                />
              </button>
            </div>

            <div className="bg-amber-50 border border-amber-200 text-amber-900 rounded-2xl p-4 flex items-start gap-3 text-xs leading-relaxed">
              <ShieldCheck size={18} className="shrink-0 text-amber-700 mt-0.5" />
              <span>
                <strong>Venta exclusiva para mayores de 18 años.</strong> El repartidor debe verificar la cédula del cliente antes de entregar el pedido.
              </span>
            </div>
          </div>
        )}

        {/* Logo, portada y descripción */}
        <div className="bg-white border border-[#E3E8E4] rounded-2xl p-5 space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
            <div>
              <p className="text-xs font-bold text-[#6B7A70] mb-1.5">Logo</p>
              <input
                ref={logoRef}
                type="file"
                accept="image/*"
                className="hidden"
                onChange={e => {
                  const f = e.target.files?.[0]
                  if (!f) return
                  setLogoFile(f)
                  setLogoUrl(URL.createObjectURL(f))
                }}
              />
              <button
                type="button"
                onClick={() => logoRef.current?.click()}
                className="w-full h-24 rounded-xl border-2 border-dashed border-[#E3E8E4] hover:border-[#0F5132] flex items-center justify-center overflow-hidden"
              >
                {logoUrl ? (
                  <img src={logoUrl} alt="Logo" className="w-full h-full object-cover" />
                ) : (
                  <span className="flex flex-col items-center gap-1 text-xs text-[#6B7A70]">
                    <Store size={18} /> Subir logo
                  </span>
                )}
              </button>
            </div>

            <div className="sm:col-span-2">
              <p className="text-xs font-bold text-[#6B7A70] mb-1.5">Portada</p>
              <input
                ref={coverRef}
                type="file"
                accept="image/*"
                className="hidden"
                onChange={e => {
                  const f = e.target.files?.[0]
                  if (!f) return
                  setCoverFile(f)
                  setCoverUrl(URL.createObjectURL(f))
                }}
              />
              <button
                type="button"
                onClick={() => coverRef.current?.click()}
                className="w-full h-24 rounded-xl border-2 border-dashed border-[#E3E8E4] hover:border-[#0F5132] flex items-center justify-center overflow-hidden"
              >
                {coverUrl ? (
                  <img src={coverUrl} alt="Portada" className="w-full h-full object-cover" />
                ) : (
                  <span className="flex flex-col items-center gap-1 text-xs text-[#6B7A70]">
                    <ImageIcon size={18} /> Subir portada
                  </span>
                )}
              </button>
            </div>
          </div>

          <label className="block text-xs font-bold text-[#6B7A70]">
            Descripción
            <textarea
              value={description}
              onChange={e => setDescription(e.target.value)}
              rows={2}
              className="w-full mt-1.5 bg-[#F4F6F3] border border-[#E3E8E4] rounded-xl px-3 py-2 text-sm text-[#12251A] resize-none"
            />
          </label>
        </div>

        {/* Botón amarillo Guardar cambios */}
        <div>
          <button
            type="submit"
            disabled={saving}
            className="inline-flex items-center gap-2 px-6 py-3 rounded-xl bg-[#FFD400] hover:brightness-95 text-[#082A1A] text-sm font-extrabold shadow-sm disabled:opacity-60 transition"
          >
            <Save size={16} />
            {saving ? 'Guardando…' : 'Guardar cambios'}
          </button>
        </div>
      </form>
    </div>
  )
}
