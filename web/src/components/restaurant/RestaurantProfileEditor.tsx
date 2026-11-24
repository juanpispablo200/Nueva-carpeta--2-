import { useRef, useState } from 'react'
import { Store, Upload, ImageIcon } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import { uploadPublicImage } from '../../lib/storage'
import { BUSINESS_LABEL, type Restaurant } from '../../lib/types'
import { Input, SectionHeader } from '../ui'

interface Props {
  restaurant: Restaurant
  onSaved: (updated: Restaurant) => void
}

/**
 * Perfil editable del negocio para su dueño: actualiza solo columnas permitidas por
 * `guard_restaurant_columns` (nombre, descripción, tiempos, teléfono, logo y portada).
 */
export default function RestaurantProfileEditor({ restaurant, onSaved }: Props) {
  const [name, setName] = useState(restaurant.name)
  const [description, setDescription] = useState(restaurant.description ?? '')
  const [deliveryTime, setDeliveryTime] = useState(restaurant.delivery_time ?? '30-45 min')
  const [phone, setPhone] = useState(restaurant.phone ?? '')
  const [logoUrl, setLogoUrl] = useState(restaurant.logo_url ?? '')
  const [coverUrl, setCoverUrl] = useState(restaurant.cover_url ?? '')
  const [logoFile, setLogoFile] = useState<File | null>(null)
  const [coverFile, setCoverFile] = useState<File | null>(null)
  const [saving, setSaving] = useState(false)
  const [msg, setMsg] = useState<{ type: 'ok' | 'err'; text: string } | null>(null)

  const logoRef = useRef<HTMLInputElement>(null)
  const coverRef = useRef<HTMLInputElement>(null)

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

      const patch = {
        name:          name.trim(),
        description:   description.trim(),
        delivery_time: deliveryTime.trim() || '30-45 min',
        phone:         phone.trim() || null,
        logo_url:      nextLogo,
        cover_url:     nextCover,
      }
      const { error } = await supabase.from('restaurants').update(patch).eq('id', restaurant.id)
      if (error) throw error

      setLogoFile(null)
      setCoverFile(null)
      setLogoUrl(nextLogo)
      setCoverUrl(nextCover)
      onSaved({ ...restaurant, ...patch })
      setMsg({ type: 'ok', text: 'Datos e imágenes del negocio guardados.' })
    } catch (err: unknown) {
      setMsg({ type: 'err', text: err instanceof Error ? err.message : 'No se pudo guardar.' })
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="space-y-5">
      <SectionHeader
        title="Mi Negocio"
        description={`Tipo: ${BUSINESS_LABEL[restaurant.business_type ?? 'restaurante']}${restaurant.permit_number ? ` · Permiso: ${restaurant.permit_number}` : ''}`}
      />

      {msg && (
        <div role="status" className={`rounded-lg px-4 py-2 text-sm ${msg.type === 'ok' ? 'bg-emerald-50 text-emerald-800' : 'bg-red-50 text-red-700'}`}>
          {msg.text}
        </div>
      )}

      <form onSubmit={save} className="card p-5 space-y-4">
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <div>
            <p className="text-xs font-semibold text-[var(--color-ink-sub)] mb-1.5">Logo</p>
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
              className="w-full h-28 rounded-[var(--radius-lg)] border-2 border-dashed border-[var(--color-border)] hover:border-[var(--color-brand-700)] flex items-center justify-center overflow-hidden"
            >
              {logoUrl ? (
                <img src={logoUrl} alt="Logo" className="w-full h-full object-cover" />
              ) : (
                <span className="flex flex-col items-center gap-1 text-xs text-[var(--color-ink-muted)]">
                  <Store size={18} /> Subir logo
                </span>
              )}
            </button>
          </div>

          <div className="sm:col-span-2">
            <p className="text-xs font-semibold text-[var(--color-ink-sub)] mb-1.5">Portada</p>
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
              className="w-full h-28 rounded-[var(--radius-lg)] border-2 border-dashed border-[var(--color-border)] hover:border-[var(--color-brand-700)] flex items-center justify-center overflow-hidden"
            >
              {coverUrl ? (
                <img src={coverUrl} alt="Portada" className="w-full h-full object-cover" />
              ) : (
                <span className="flex flex-col items-center gap-1 text-xs text-[var(--color-ink-muted)]">
                  <ImageIcon size={18} /> Subir portada
                </span>
              )}
            </button>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <label className="text-xs font-medium">
            Nombre visible *
            <Input value={name} onChange={e => setName(e.target.value)} required className="mt-1" />
          </label>
          <label className="text-xs font-medium">
            Tiempo de entrega estimado
            <Input value={deliveryTime} onChange={e => setDeliveryTime(e.target.value)} placeholder="25-35 min" className="mt-1" />
          </label>
          <label className="text-xs font-medium sm:col-span-2">
            Descripción
            <textarea
              value={description}
              onChange={e => setDescription(e.target.value)}
              rows={2}
              className="input mt-1 resize-none"
            />
          </label>
          <label className="text-xs font-medium">
            Celular / WhatsApp
            <Input value={phone} onChange={e => setPhone(e.target.value)} placeholder="0991234567" className="mt-1" />
          </label>
          <div className="flex items-end">
            <button type="submit" disabled={saving} className="btn-primary w-full justify-center">
              <Upload size={15} />
              {saving ? 'Guardando…' : 'Guardar perfil'}
            </button>
          </div>
        </div>
      </form>
    </div>
  )
}
