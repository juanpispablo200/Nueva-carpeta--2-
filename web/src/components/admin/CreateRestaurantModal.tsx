import { useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { X, Store, AlertCircle, Upload, ImageIcon } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import { uploadPublicImage } from '../../lib/storage'
import type { BusinessType, Restaurant } from '../../lib/types'

interface Props {
  /** Si se pasa, edita el negocio existente; si no, crea uno nuevo. */
  initial?:  Restaurant | null
  onClose:   () => void
  onSuccess: () => void
}

const CATEGORIES_BY_TYPE: Record<BusinessType, string[]> = {
  restaurante: ['Hamburguesas', 'Pizza & Pastas', 'Sushi & Ramen', 'Pollo & Parrilla', 'Comida Típica', 'Comida rápida', 'Café & Postres', 'Saludable', 'Mariscos', 'Tacos', 'Otro'],
  tienda:      ['Minimarket', 'Abarrotes', 'Panadería', 'Lácteos & Frutas', 'Snacks & Bebidas', 'Otro'],
  farmacia:    ['Venta Libre (OTC)', 'Vitaminas & Suplementos', 'Cuidado Personal', 'Primeros Auxilios', 'Otro'],
  licoreria:   ['Cervezas & Vinos', 'Destilados & Cocteles', 'Licores Variados', 'Otro'],
}

export default function CreateRestaurantModal({ initial, onClose, onSuccess }: Props) {
  const isEdit = !!initial
  const [form, setForm] = useState({
    name:          initial?.name ?? '',
    category:      initial?.category ?? '',
    business_type: (initial?.business_type ?? 'restaurante') as BusinessType,
    permit_number: initial?.permit_number ?? '',
    description:   initial?.description ?? '',
    delivery_time: initial?.delivery_time ?? '30-45 min',
    delivery_fee:  initial?.delivery_fee ?? 1.50,
    min_order:     initial?.min_order ?? 5.00,
    phone:         initial?.phone ?? '',
    brand_color:   initial?.brand_color ?? '#1A6B3C',
    logo_url:      initial?.logo_url ?? '',
    cover_url:     initial?.cover_url ?? '',
    is_featured:   initial?.is_featured ?? false,
  })
  const [logoFile, setLogoFile] = useState<File | null>(null)
  const [coverFile, setCoverFile] = useState<File | null>(null)
  const [logoPreview, setLogoPreview] = useState(initial?.logo_url ?? '')
  const [coverPreview, setCoverPreview] = useState(initial?.cover_url ?? '')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const logoInputRef = useRef<HTMLInputElement>(null)
  const coverInputRef = useRef<HTMLInputElement>(null)

  function set<K extends keyof typeof form>(k: K, v: (typeof form)[K]) {
    setForm(f => ({ ...f, [k]: v }))
  }

  function pickFile(kind: 'logo' | 'cover', e: React.ChangeEvent<HTMLInputElement>) {
    const f = e.target.files?.[0]
    if (!f) return
    const preview = URL.createObjectURL(f)
    if (kind === 'logo') {
      setLogoFile(f)
      setLogoPreview(preview)
    } else {
      setCoverFile(f)
      setCoverPreview(preview)
    }
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    if (!form.name.trim() || !form.category.trim()) {
      setError('Nombre y categoría son obligatorios')
      return
    }
    setError('')
    setLoading(true)
    try {
      const targetId = initial?.id ?? `biz_${Date.now().toString(36)}`
      let finalLogo = form.logo_url.trim()
      let finalCover = form.cover_url.trim()

      if (logoFile) {
        finalLogo = await uploadPublicImage(`businesses/${targetId}/logo`, logoFile, 512)
      }
      if (coverFile) {
        finalCover = await uploadPublicImage(`businesses/${targetId}/cover`, coverFile, 1200)
      }

      const payload = {
        name:          form.name.trim(),
        category:      form.category.trim(),
        business_type: form.business_type,
        permit_number: form.permit_number.trim() || null,
        description:   form.description.trim(),
        delivery_time: form.delivery_time.trim() || '30-45 min',
        delivery_fee:  Number(form.delivery_fee) || 0,
        min_order:     Number(form.min_order) || 0,
        phone:         form.phone.trim() || null,
        brand_color:   form.brand_color || '#1A6B3C',
        logo_url:      finalLogo,
        cover_url:     finalCover,
        is_featured:   form.is_featured,
      }

      if (isEdit && initial) {
        const { error: err } = await supabase.from('restaurants').update(payload).eq('id', initial.id)
        if (err) throw err
      } else {
        const { error: err } = await supabase.from('restaurants').insert({
          id:           targetId,
          ...payload,
          is_open:      true,
          is_active:    true,
          rating:       0,
          review_count: 0,
          owner_id:     null,
        })
        if (err) throw err
      }

      onSuccess()
      onClose()
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Error al guardar el negocio')
    } finally {
      setLoading(false)
    }
  }

  const categoryOptions = CATEGORIES_BY_TYPE[form.business_type] ?? CATEGORIES_BY_TYPE.restaurante

  return createPortal(
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/40 backdrop-blur-sm overflow-y-auto">
      <div className="card w-full max-w-lg p-6 animate-in my-auto max-h-[92vh] overflow-y-auto">
        <div className="flex items-center justify-between mb-5">
          <div className="flex items-center gap-2">
            <div className="w-8 h-8 rounded-[var(--radius-md)] bg-[var(--color-brand-100)] flex items-center justify-center">
              <Store size={16} className="text-[var(--color-brand-700)]" />
            </div>
            <h2 className="font-display text-lg font-bold text-[var(--color-ink)]">
              {isEdit ? `Editar: ${initial?.name}` : 'Nuevo negocio'}
            </h2>
          </div>
          <button type="button" onClick={onClose} className="text-[var(--color-ink-muted)] hover:text-[var(--color-ink)] transition-colors" aria-label="Cerrar">
            <X size={20} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-3.5">
          {/* Imágenes: Portada y Logo */}
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                Logo cuadrado
              </label>
              <input ref={logoInputRef} type="file" accept="image/*" onChange={e => pickFile('logo', e)} className="hidden" />
              <button
                type="button"
                onClick={() => logoInputRef.current?.click()}
                className="w-full h-24 rounded-[var(--radius-lg)] border-2 border-dashed border-[var(--color-border)] hover:border-[var(--color-brand-700)] flex flex-col items-center justify-center overflow-hidden transition-colors"
              >
                {logoPreview ? (
                  <img src={logoPreview} alt="Logo" className="w-full h-full object-cover" />
                ) : (
                  <span className="flex flex-col items-center gap-1 text-xs text-[var(--color-ink-muted)]">
                    <Upload size={16} /> Subir logo
                  </span>
                )}
              </button>
            </div>

            <div className="sm:col-span-2">
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                Portada (16:9)
              </label>
              <input ref={coverInputRef} type="file" accept="image/*" onChange={e => pickFile('cover', e)} className="hidden" />
              <button
                type="button"
                onClick={() => coverInputRef.current?.click()}
                className="w-full h-24 rounded-[var(--radius-lg)] border-2 border-dashed border-[var(--color-border)] hover:border-[var(--color-brand-700)] flex flex-col items-center justify-center overflow-hidden transition-colors"
              >
                {coverPreview ? (
                  <img src={coverPreview} alt="Portada" className="w-full h-full object-cover" />
                ) : (
                  <span className="flex flex-col items-center gap-1 text-xs text-[var(--color-ink-muted)]">
                    <ImageIcon size={16} /> Subir portada
                  </span>
                )}
              </button>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1">URL del logo (opcional)</label>
              <input
                value={form.logo_url}
                onChange={e => { set('logo_url', e.target.value); setLogoFile(null); setLogoPreview(e.target.value) }}
                placeholder="https://..."
                className="input text-xs"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1">URL de portada (opcional)</label>
              <input
                value={form.cover_url}
                onChange={e => { set('cover_url', e.target.value); setCoverFile(null); setCoverPreview(e.target.value) }}
                placeholder="https://..."
                className="input text-xs"
              />
            </div>
          </div>

          {/* Tipo y Permiso */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                Tipo de negocio *
              </label>
              <select
                value={form.business_type}
                onChange={e => {
                  const next = e.target.value as BusinessType
                  setForm(f => ({
                    ...f,
                    business_type: next,
                    category: CATEGORIES_BY_TYPE[next].includes(f.category) ? f.category : '',
                  }))
                }}
                className="input cursor-pointer"
              >
                <option value="restaurante">Restaurante</option>
                <option value="tienda">Tienda</option>
                <option value="farmacia">Farmacia (solo venta libre)</option>
                <option value="licoreria">Licorería (solo +18)</option>
              </select>
            </div>

            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                Permiso sanitario / municipal
              </label>
              <input
                value={form.permit_number}
                onChange={e => set('permit_number', e.target.value)}
                placeholder="Ej: ARCSA-2026-001"
                className="input"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                Nombre del negocio *
              </label>
              <input
                required
                value={form.name}
                onChange={e => set('name', e.target.value)}
                placeholder="Ej: Farmacia Vida Sana"
                className="input"
              />
            </div>

            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                Categoría *
              </label>
              <select value={form.category} onChange={e => set('category', e.target.value)} className="input cursor-pointer" required>
                <option value="">Seleccionar categoría…</option>
                {!categoryOptions.includes(form.category) && form.category && (
                  <option value={form.category}>{form.category}</option>
                )}
                {categoryOptions.map(c => <option key={c} value={c}>{c}</option>)}
              </select>
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
              Descripción
            </label>
            <textarea
              value={form.description}
              onChange={e => set('description', e.target.value)}
              placeholder="Breve descripción visible en la app…"
              rows={2}
              className="w-full border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-ink)] text-sm rounded-[var(--radius-md)] px-3 py-2 placeholder:text-[var(--color-ink-sub)] focus:outline-none focus:ring-2 focus:ring-[var(--color-brand-700)] resize-none"
            />
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1">Tiempo</label>
              <input value={form.delivery_time} onChange={e => set('delivery_time', e.target.value)} placeholder="25-35 min" className="input" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1">Envío ($)</label>
              <input type="number" min="0" step="0.01" value={form.delivery_fee} onChange={e => set('delivery_fee', parseFloat(e.target.value) || 0)} className="input" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1">Mínimo ($)</label>
              <input type="number" min="0" step="0.01" value={form.min_order} onChange={e => set('min_order', parseFloat(e.target.value) || 0)} className="input" />
            </div>
            <div>
              <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1">WhatsApp</label>
              <input value={form.phone} onChange={e => set('phone', e.target.value)} placeholder="0991234567" className="input" />
            </div>
          </div>

          <label className="flex items-center gap-2 text-sm text-[var(--color-ink-muted)] cursor-pointer select-none">
            <input
              type="checkbox"
              checked={form.is_featured}
              onChange={e => set('is_featured', e.target.checked)}
              className="w-4 h-4 accent-[var(--color-brand-700)]"
            />
            Destacar en el inicio de la app
          </label>

          {error && (
            <div className="flex items-start gap-2 bg-red-50 border border-red-200 text-red-700 text-sm rounded-[var(--radius-md)] px-3 py-2.5" role="alert">
              <AlertCircle size={15} className="shrink-0 mt-0.5" />
              <span>{error}</span>
            </div>
          )}

          <div className="flex gap-2 pt-2">
            <button type="button" onClick={onClose} className="btn-ghost flex-1 justify-center" disabled={loading}>
              Cancelar
            </button>
            <button type="submit" className="btn-primary flex-1 justify-center" disabled={loading}>
              {loading ? (
                <span className="flex items-center gap-2">
                  <span className="w-4 h-4 border-2 border-white border-t-transparent rounded-full animate-spin" />
                  Guardando…
                </span>
              ) : isEdit ? 'Guardar cambios' : 'Crear negocio'}
            </button>
          </div>
        </form>
      </div>
    </div>,
    document.body
  )
}
