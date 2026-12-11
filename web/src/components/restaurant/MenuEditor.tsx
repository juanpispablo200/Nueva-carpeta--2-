import { useEffect, useRef, useState } from 'react'
import { Plus, Pencil, Trash2, Package, Upload, X, ImageIcon, Search, FileSpreadsheet, Download } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import { uploadPublicImage } from '../../lib/storage'
import { buildSampleCsv, parseProductsCsv, type ParsedCsvProduct } from '../../lib/csvProducts'
import type { BusinessType, Dish } from '../../lib/types'
import { Skeleton, EmptyState, Input, SectionHeader } from '../ui'

interface Props { restaurantId: string }

const EMPTY: Omit<Dish, 'id' | 'restaurant_id' | 'restaurant_name'> = {
  section_name: '', name: '', description: '', price: 0,
  image_url: '', is_available: true, is_popular: false, is_offer: false, offer_badge: null, requires_prescription: false, stock: null,
}

export default function MenuEditor({ restaurantId }: Props) {
  const [dishes,       setDishes]       = useState<Dish[]>([])
  const [loading,      setLoading]      = useState(true)
  const [editing,      setEditing]      = useState<Dish | null | 'new'>(null)
  const [form,         setForm]         = useState(EMPTY)
  const [saving,       setSaving]       = useState(false)
  const [msg,          setMsg]          = useState<{ type: 'ok' | 'err'; text: string } | null>(null)
  const [imageFile,    setImageFile]    = useState<File | null>(null)
  const [imagePreview, setImagePreview] = useState<string | null>(null)
  const [uploading,    setUploading]    = useState(false)
  // Tipo de negocio: decide avisos OTC (farmacia) o +18 (licorería) y plantilla CSV.
  const [businessType,  setBusinessType]  = useState<BusinessType | null>(null)
  const isPharmacy = businessType === 'farmacia'
  const isLiquor   = businessType === 'licoreria'
  const isStore    = businessType === 'tienda'
  const isRetail   = isPharmacy || isStore
  const [otcConfirmed,  setOtcConfirmed]  = useState(false)
  const [search,        setSearch]        = useState('')
  const [sectionFilter, setSectionFilter] = useState('todas')

  // Carga masiva CSV
  const [csvOpen,       setCsvOpen]       = useState(false)
  const [csvRows,       setCsvRows]       = useState<ParsedCsvProduct[]>([])
  const [csvErrors,     setCsvErrors]     = useState<string[]>([])
  const [csvOtcOk,      setCsvOtcOk]      = useState(false)
  const [importingCsv,  setImportingCsv]  = useState(false)
  const csvInputRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    supabase.from('restaurants').select('business_type').eq('id', restaurantId).maybeSingle()
      .then(({ data }) => setBusinessType((data?.business_type as BusinessType) ?? null))
  }, [restaurantId])
  const fileInputRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    setLoading(true)
    supabase.from('dishes').select('*').eq('restaurant_id', restaurantId).order('section_name')
      .then(({ data }) => { setDishes((data as Dish[]) ?? []); setLoading(false) })
  }, [restaurantId])

  const sections = [...new Set(dishes.map(d => d.section_name))]

  async function toggleAvailable(dish: Dish) {
    const { error } = await supabase.from('dishes').update({ is_available: !dish.is_available }).eq('id', dish.id)
    if (error) {
      setMsg({ type: 'err', text: error.message })
      return
    }
    setDishes(p => p.map(d => d.id === dish.id ? { ...d, is_available: !d.is_available } : d))
  }

  async function deleteDish(id: string) {
    if (!confirm('¿Eliminar este producto?')) return
    const { error } = await supabase.from('dishes').delete().eq('id', id)
    if (error) {
      setMsg({ type: 'err', text: error.message })
      return
    }
    setDishes(p => p.filter(d => d.id !== id))
  }

  function openEdit(dish: Dish) {
    setEditing(dish)
    setOtcConfirmed(false)
    setForm({
      section_name: dish.section_name, name: dish.name, description: dish.description,
      price: dish.price, image_url: dish.image_url, is_available: dish.is_available,
      is_popular: dish.is_popular, is_offer: dish.is_offer, offer_badge: dish.offer_badge,
      requires_prescription: dish.requires_prescription ?? false,
      stock: dish.stock ?? null,
    })
    setImageFile(null)
    setImagePreview(dish.image_url || null)
  }

  function openNew() {
    setEditing('new')
    setOtcConfirmed(false)
    setForm(EMPTY)
    setImageFile(null)
    setImagePreview(null)
  }

  function handleFileChange(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0]
    if (!file) return
    setImageFile(file)
    setImagePreview(URL.createObjectURL(file))
    setForm(f => ({ ...f, image_url: '' })) // limpiar URL manual
  }

  async function save(e: React.FormEvent) {
    e.preventDefault()
    if (!form.name.trim() || form.price <= 0) {
      setMsg({ type: 'err', text: 'Nombre y precio son obligatorios' })
      return
    }
    if (isPharmacy && !otcConfirmed) {
      setMsg({ type: 'err', text: 'Confirma que el producto es de venta libre (sin receta). Medicamentos con receta no se pueden vender.' })
      return
    }
    setSaving(true); setMsg(null)

    try {
      let finalImageUrl = form.image_url

      // Si hay archivo nuevo, comprimir y subir primero
      if (imageFile) {
        setUploading(true)
        finalImageUrl = await uploadPublicImage(restaurantId, imageFile, 800)
        setUploading(false)
      }

      const payload = { ...form, image_url: finalImageUrl, requires_prescription: false }

      if (editing && editing !== 'new') {
        const { error } = await supabase.from('dishes').update(payload).eq('id', editing.id)
        if (error) throw error
        setDishes(p => p.map(d => d.id === (editing as Dish).id ? { ...d, ...payload } : d))
      } else {
        const newDish = { ...payload, id: `d_${Date.now()}`, restaurant_id: restaurantId, restaurant_name: '' }
        const { data, error } = await supabase.from('dishes').insert(newDish).select().single()
        if (error) throw error
        if (data) setDishes(p => [...p, data as Dish])
      }

      setEditing(null)
      setForm(EMPTY)
      setImageFile(null)
      setImagePreview(null)
      setMsg({ type: 'ok', text: 'Guardado correctamente' })
      setTimeout(() => setMsg(null), 3000)
    } catch (err: any) {
      setUploading(false)
      setMsg({ type: 'err', text: err.message ?? 'Error al guardar. Intenta de nuevo.' })
    } finally {
      setSaving(false)
    }
  }

  function openCsvImport() {
    setEditing(null)
    setCsvRows([])
    setCsvErrors([])
    setCsvOtcOk(false)
    setCsvOpen(true)
  }

  function downloadTemplate() {
    const csv = buildSampleCsv(businessType)
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `plantilla_${businessType ?? 'productos'}_jagoo.csv`
    a.click()
    URL.revokeObjectURL(url)
  }

  function handleCsvFile(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0]
    if (!file) return
    const reader = new FileReader()
    reader.onload = () => {
      const parsed = parseProductsCsv(String(reader.result ?? ''))
      setCsvRows(parsed.rows)
      setCsvErrors(parsed.errors)
    }
    reader.readAsText(file, 'utf-8')
    e.target.value = ''
  }

  async function importCsvRows() {
    if (csvRows.length === 0) return
    if (isPharmacy && !csvOtcOk) {
      setMsg({ type: 'err', text: 'Confirma que todos los productos del CSV son de venta libre (sin receta).' })
      return
    }
    setImportingCsv(true)
    setMsg(null)
    try {
      const baseTs = Date.now()
      const records = csvRows.map((r, idx) => ({
        id: `d_${baseTs}_${idx}`,
        restaurant_id: restaurantId,
        restaurant_name: '',
        section_name: r.section_name,
        name: r.name,
        description: r.description,
        price: r.price,
        image_url: r.image_url,
        is_available: r.is_available,
        is_popular: false,
        is_offer: false,
        offer_badge: null,
        requires_prescription: false,
      }))

      const inserted: Dish[] = []
      for (let i = 0; i < records.length; i += 100) {
        const chunk = records.slice(i, i + 100)
        const { data, error } = await supabase.from('dishes').insert(chunk).select()
        if (error) throw error
        if (data) inserted.push(...(data as Dish[]))
      }

      setDishes(prev => [...prev, ...inserted])
      setCsvOpen(false)
      setCsvRows([])
      setCsvErrors([])
      setMsg({ type: 'ok', text: `Se importaron ${inserted.length} productos correctamente.` })
      setTimeout(() => setMsg(null), 4000)
    } catch (err: any) {
      setMsg({ type: 'err', text: err.message ?? 'Error al importar el archivo CSV.' })
    } finally {
      setImportingCsv(false)
    }
  }

  return (
    <div>
      <SectionHeader title={isRetail ? 'Productos' : 'Catálogo / Menú'}>
        <div className="flex items-center gap-2">
          <button className="btn-ghost" onClick={openCsvImport}>
            <FileSpreadsheet size={15} /> Importar CSV
          </button>
          <button className="btn-primary" onClick={openNew}>
            <Plus size={15} /> Nuevo producto
          </button>
        </div>
      </SectionHeader>

      {msg && (
        <div className={`mb-4 px-4 py-2.5 rounded-[var(--radius-md)] text-sm font-medium animate-in
          ${msg.type === 'ok' ? 'bg-emerald-50 text-emerald-700' : 'bg-red-50 text-red-700'}`}>
          {msg.text}
        </div>
      )}

      {(() => {
        const lowStockCount = dishes.filter(d => typeof d.stock === 'number' && d.stock <= 5).length
        if (lowStockCount === 0) return null
        return (
          <div className="mb-4 px-4 py-3 rounded-[var(--radius-md)] bg-amber-50 border border-amber-200 text-amber-900 text-xs font-medium flex items-center justify-between gap-3">
            <span>
              <strong>Alerta de inventario:</strong> {lowStockCount} producto{lowStockCount !== 1 ? 's' : ''} con stock bajo (≤ 5) o agotado. El inventario se descuenta automáticamente en cada pedido.
            </span>
          </div>
        )
      })()}

      {/* Panel de carga masiva CSV */}
      {csvOpen && (
        <div className="card p-5 mb-6 animate-in">
          <div className="flex items-center justify-between mb-3">
            <div>
              <p className="font-display font-bold text-[var(--color-ink)]">Carga masiva de productos (CSV / Excel)</p>
              <p className="text-xs text-[var(--color-ink-sub)]">
                Sube un archivo .csv exportado desde Excel con columnas: nombre, seccion, precio, descripcion, imagen_url, disponible.
              </p>
            </div>
            <button type="button" onClick={() => setCsvOpen(false)} aria-label="Cerrar importación CSV" title="Cerrar" className="btn-ghost p-1">
              <X size={16} />
            </button>
          </div>

          <div className="flex flex-wrap items-center gap-2 mb-4">
            <input
              ref={csvInputRef}
              type="file"
              accept=".csv,text/csv"
              onChange={handleCsvFile}
              className="hidden"
            />
            <button type="button" onClick={() => csvInputRef.current?.click()} className="btn-primary">
              <Upload size={14} /> Seleccionar archivo CSV
            </button>
            <button type="button" onClick={downloadTemplate} className="btn-ghost">
              <Download size={14} /> Descargar plantilla
            </button>
          </div>

          {isLiquor && (
            <div className="mb-3 rounded-md border border-amber-300 bg-amber-50 p-3 text-xs text-amber-900">
              Política +18: todos los productos de licorería se marcan automáticamente para mayores de edad y el repartidor validará la cédula al entregar.
            </div>
          )}

          {isPharmacy && (
            <div className="mb-3 rounded-md border border-amber-300 bg-amber-50 p-3 text-xs text-amber-900">
              <p className="font-semibold">Solo productos de venta libre (sin receta médica)</p>
              <label className="mt-1.5 flex items-center gap-2 cursor-pointer">
                <input type="checkbox" checked={csvOtcOk} onChange={e => setCsvOtcOk(e.target.checked)} className="w-4 h-4" />
                Confirmo que todos los productos del CSV son de venta libre y no requieren receta.
              </label>
            </div>
          )}

          {csvErrors.length > 0 && (
            <div className="mb-3 rounded-md bg-red-50 p-3 text-xs text-red-700 space-y-1">
              <p className="font-semibold">Observaciones ({csvErrors.length}):</p>
              {csvErrors.slice(0, 5).map((e, idx) => <p key={idx}>• {e}</p>)}
              {csvErrors.length > 5 && <p>… y {csvErrors.length - 5} más.</p>}
            </div>
          )}

          {csvRows.length > 0 && (
            <>
              <p className="text-xs font-semibold text-[var(--color-ink)] mb-2">
                Vista previa ({csvRows.length} productos listos para importar):
              </p>
              <div className="overflow-x-auto border border-[var(--color-border)] rounded-[var(--radius-md)] mb-4">
                <table className="w-full text-xs text-left">
                  <thead className="bg-[var(--color-bg)] text-[var(--color-ink-sub)]">
                    <tr>
                      <th className="px-3 py-2">Nombre</th>
                      <th className="px-3 py-2">Sección</th>
                      <th className="px-3 py-2">Precio</th>
                      <th className="px-3 py-2">Disponible</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[var(--color-border)]">
                    {csvRows.slice(0, 8).map((r, i) => (
                      <tr key={i}>
                        <td className="px-3 py-1.5 font-medium text-[var(--color-ink)]">{r.name}</td>
                        <td className="px-3 py-1.5 text-[var(--color-ink-sub)]">{r.section_name}</td>
                        <td className="px-3 py-1.5 font-semibold text-[var(--color-brand-700)]">${r.price.toFixed(2)}</td>
                        <td className="px-3 py-1.5">{r.is_available ? 'Sí' : 'No'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <div className="flex gap-2">
                <button
                  type="button"
                  disabled={importingCsv}
                  onClick={importCsvRows}
                  className="btn-primary disabled:opacity-50"
                >
                  {importingCsv ? 'Importando…' : `Importar ${csvRows.length} productos`}
                </button>
                <button type="button" onClick={() => setCsvOpen(false)} className="btn-ghost">
                  Cancelar
                </button>
              </div>
            </>
          )}
        </div>
      )}

      {/* Formulario de edición */}
      {editing !== null && (
        <form onSubmit={save} className="card p-5 mb-6 animate-in">
          <div className="flex items-center justify-between mb-4">
            <p className="font-display font-bold text-[var(--color-ink)]">
              {editing === 'new' ? (isRetail ? 'Nuevo producto' : 'Nuevo plato') : `Editar: ${(editing as Dish).name}`}
            </p>
            <button type="button" onClick={() => setEditing(null)} aria-label="Cerrar formulario" title="Cerrar" className="btn-ghost p-1">
              <X size={16} />
            </button>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            {/* Imagen */}
            <div className="sm:col-span-2">
              <p className="text-xs font-semibold text-[var(--color-ink-sub)] mb-2">Imagen del plato</p>
              <div className="flex gap-3 items-start">
                {/* Preview */}
                <div
                  className="w-24 h-24 rounded-[var(--radius-lg)] border-2 border-dashed border-[var(--color-border)] flex items-center justify-center overflow-hidden shrink-0 cursor-pointer hover:border-[var(--color-brand-700)] transition-colors"
                  onClick={() => fileInputRef.current?.click()}
                >
                  {imagePreview ? (
                    <img src={imagePreview} alt="Preview" className="w-full h-full object-cover" />
                  ) : (
                    <ImageIcon size={28} className="text-[var(--color-ink-sub)]" />
                  )}
                </div>

                <div className="flex-1">
                  <input
                    ref={fileInputRef}
                    type="file"
                    accept="image/*"
                    onChange={handleFileChange}
                    className="hidden"
                  />
                  <button
                    type="button"
                    onClick={() => fileInputRef.current?.click()}
                    className="flex items-center gap-2 px-3 py-2 rounded-[var(--radius-md)] border border-[var(--color-border)] text-sm text-[var(--color-ink-muted)] hover:border-[var(--color-brand-700)] hover:text-[var(--color-ink)] transition-colors mb-2"
                  >
                    <Upload size={14} />
                    {imageFile ? 'Cambiar imagen' : 'Subir imagen'}
                  </button>
                  {imageFile && (
                    <p className="text-xs text-[var(--color-ink-sub)]">{imageFile.name}</p>
                  )}
                  <p className="text-xs text-[var(--color-ink-sub)] mt-1">O pega una URL:</p>
                  <Input
                    placeholder="https://..."
                    value={form.image_url}
                    onChange={e => {
                      setForm(f => ({ ...f, image_url: e.target.value }))
                      if (e.target.value) {
                        setImageFile(null)
                        setImagePreview(e.target.value)
                      }
                    }}
                    className="mt-1 text-xs"
                  />
                </div>
              </div>
            </div>

            <Input
              required
              placeholder="Nombre del plato *"
              value={form.name}
              onChange={e => setForm(f => ({ ...f, name: e.target.value }))}
              className="sm:col-span-2"
            />

            <Input
              placeholder="Sección (ej: Hamburguesas, Bebidas)"
              value={form.section_name}
              onChange={e => setForm(f => ({ ...f, section_name: e.target.value }))}
            />

            <Input
              type="number"
              min="0"
              step="0.01"
              placeholder="Precio ($) *"
              value={form.price || ''}
              onChange={e => setForm(f => ({ ...f, price: parseFloat(e.target.value) || 0 }))}
            />

            <textarea
              placeholder="Descripción del plato"
              value={form.description}
              onChange={e => setForm(f => ({ ...f, description: e.target.value }))}
              rows={2}
              className="sm:col-span-2 w-full border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-ink)] text-sm rounded-[var(--radius-md)] px-3 py-2 placeholder:text-[var(--color-ink-muted)] focus:outline-none focus:ring-2 focus:ring-[var(--color-brand-700)] resize-none"
            />

            <Input
              placeholder="Badge oferta (ej: -20%)"
              value={form.offer_badge ?? ''}
              onChange={e => setForm(f => ({ ...f, offer_badge: e.target.value || null }))}
            />

            {isRetail && (
              <Input
                type="number"
                min="0"
                step="1"
                placeholder="Stock en unidades (ej: 12)"
                value={form.stock ?? ''}
                onChange={e => {
                  const raw = e.target.value
                  setForm(f => ({ ...f, stock: raw === '' ? null : Math.max(0, parseInt(raw, 10) || 0) }))
                }}
              />
            )}
          </div>

          {/* Toggles */}
          {isPharmacy && (
            <div className="mt-4 rounded-md border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900" role="note">
              <p className="font-semibold">Solo medicamentos de venta libre, sin receta</p>
              <label className="mt-2 flex items-center gap-2 cursor-pointer">
                <input type="checkbox" checked={otcConfirmed} onChange={e => setOtcConfirmed(e.target.checked)} className="w-4 h-4" />
                Confirmo que este producto es de venta libre y no requiere receta médica
              </label>
            </div>
          )}

          <div className="flex flex-wrap gap-5 mt-4">
            {([
              ['is_available', 'Disponible'],
              ['is_popular',   'Popular'],
              ['is_offer',     'En oferta'],
            ] as const).map(([key, label]) => (
              <label key={key} className="flex items-center gap-2 cursor-pointer select-none text-sm text-[var(--color-ink-muted)]">
                <input
                  type="checkbox"
                  checked={!!form[key]}
                  onChange={e => setForm(f => ({ ...f, [key]: e.target.checked }))}
                  className="w-4 h-4 accent-[var(--color-brand-700)]"
                />
                {label}
              </label>
            ))}
          </div>

          <div className="flex gap-2 mt-5">
            <button type="submit" disabled={saving || uploading} className="btn-primary disabled:opacity-50">
              {uploading ? (
                <><span className="w-4 h-4 border-2 border-white border-t-transparent rounded-full animate-spin" />Subiendo imagen…</>
              ) : saving ? (
                <><span className="w-4 h-4 border-2 border-white border-t-transparent rounded-full animate-spin" />Guardando…</>
              ) : (
                isRetail ? 'Guardar producto' : 'Guardar plato'
              )}
            </button>
            <button type="button" onClick={() => setEditing(null)} className="btn-ghost">
              Cancelar
            </button>
          </div>
        </form>
      )}

      {/* Lista de platos */}
      {loading ? (
        <div className="space-y-2">
          {Array(4).fill(0).map((_, i) => <Skeleton key={i} className="h-16 w-full" />)}
        </div>
      ) : dishes.length === 0 ? (
        <div className="card">
          <EmptyState
            icon={<Package size={20} />}
            title="Sin platos aún"
            description="Agrega el primer plato con el botón de arriba."
            action={
              <button className="btn-primary" onClick={openNew}>
                <Plus size={15} /> Agregar plato
              </button>
            }
          />
        </div>
      ) : (
        <>
          <div className="flex flex-col sm:flex-row gap-2 mb-4">
            <div className="relative flex-1">
              <Search size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-[var(--color-ink-sub)]" />
              <Input
                value={search}
                onChange={e => setSearch(e.target.value)}
                placeholder="Buscar producto…"
                aria-label="Buscar producto"
                className="pl-8"
              />
            </div>
            {sections.length > 1 && (
              <select
                value={sectionFilter}
                onChange={e => setSectionFilter(e.target.value)}
                aria-label="Filtrar por sección"
                className="h-10 rounded-[var(--radius-md)] border border-[var(--color-border)] bg-[var(--color-surface)] px-3 text-sm text-[var(--color-ink)]"
              >
                <option value="todas">Todas las secciones ({dishes.length})</option>
                {sections.map(sec => (
                  <option key={sec} value={sec}>{sec || 'Sin sección'}</option>
                ))}
              </select>
            )}
          </div>

          {sections
            .filter(sec => sectionFilter === 'todas' || sec === sectionFilter)
            .map(sec => {
              const items = dishes.filter(d =>
                d.section_name === sec &&
                (!search.trim() || d.name.toLowerCase().includes(search.trim().toLowerCase()))
              )
              if (items.length === 0) return null
              return (
          <div key={sec} className="mb-5">
            <p className="text-xs font-bold uppercase tracking-widest text-[var(--color-ink-sub)] mb-2 px-1">
              {sec || 'Sin sección'}
            </p>
            <div className="card overflow-hidden divide-y divide-[var(--color-border)]">
              {items.map(dish => (
                <div
                  key={dish.id}
                  className="flex items-center gap-3 px-4 py-3 hover:bg-[var(--color-bg)] transition-colors"
                >
                  {/* Imagen */}
                  {dish.image_url ? (
                    <img
                      src={dish.image_url}
                      alt={dish.name}
                      className="w-12 h-12 rounded-[var(--radius-md)] object-cover shrink-0"
                    />
                  ) : (
                    <div className="w-12 h-12 rounded-[var(--radius-md)] bg-[var(--color-bg)] flex items-center justify-center shrink-0">
                      <Package size={18} className="text-[var(--color-ink-sub)]" />
                    </div>
                  )}

                  {/* Info */}
                  <div className="flex-1 min-w-0">
                    <div className="flex items-center gap-2">
                      <p className="text-sm font-semibold text-[var(--color-ink)] truncate">{dish.name}</p>
                      {dish.is_popular && (
                        <span className="text-xs px-1.5 py-0.5 rounded-full bg-amber-100 text-amber-700 font-medium shrink-0">
                          Popular
                        </span>
                      )}
                      {dish.is_offer && dish.offer_badge && (
                        <span className="text-xs px-1.5 py-0.5 rounded-full bg-red-100 text-red-600 font-medium shrink-0">
                          {dish.offer_badge}
                        </span>
                      )}
                    </div>
                    <p className="text-xs font-bold text-[var(--color-brand-700)] flex items-center flex-wrap gap-2">
                      <span>${dish.price.toFixed(2)}</span>
                      {typeof dish.stock === 'number' && (
                        <span className={`px-2 py-0.5 rounded-full text-[10.5px] font-semibold ${
                          dish.stock === 0
                            ? 'bg-red-100 text-red-700'
                            : dish.stock <= 5
                              ? 'bg-amber-100 text-amber-800'
                              : 'bg-emerald-50 text-emerald-800'
                        }`}>
                          {dish.stock === 0 ? 'Agotado (0)' : dish.stock <= 5 ? `Stock bajo: ${dish.stock}` : `Stock: ${dish.stock}`}
                        </span>
                      )}
                    </p>
                  </div>

                  {/* Toggle disponible (pill Disponible/Agotado en farmacia y tienda, switch en el resto) */}
                  {isRetail ? (
                    <button
                      type="button"
                      onClick={() => toggleAvailable(dish)}
                      className={`min-h-[36px] px-3.5 rounded-xl text-xs font-semibold shrink-0 transition-colors ${
                        dish.is_available
                          ? 'bg-[#E3F3EA] text-[#00AF57] hover:bg-[#d3ebdd]'
                          : 'border border-[#C5D0C8] bg-white text-[#55635B] hover:bg-[#F4F6F3]'
                      }`}
                    >
                      {dish.is_available ? 'Disponible' : 'Agotado'}
                    </button>
                  ) : (
                    <label className="relative inline-flex items-center cursor-pointer shrink-0" title={dish.is_available ? 'Disponible' : 'No disponible'}>
                      <input
                        type="checkbox"
                        checked={dish.is_available}
                        onChange={() => toggleAvailable(dish)}
                        className="sr-only peer"
                      />
                      <div className="w-9 h-5 bg-[var(--color-border)] rounded-full peer-checked:bg-[var(--color-brand-700)] transition-colors after:content-[''] after:absolute after:top-0.5 after:left-0.5 after:bg-white after:rounded-full after:h-4 after:w-4 after:transition-all peer-checked:after:translate-x-4" />
                    </label>
                  )}

                  <button
                    onClick={() => openEdit(dish)}
                    className="p-1.5 rounded hover:bg-[var(--color-bg)] text-[var(--color-ink-sub)] hover:text-[var(--color-ink)] transition-colors"
                    title="Editar"
                  >
                    <Pencil size={14} />
                  </button>
                  <button
                    onClick={() => deleteDish(dish.id)}
                    className="p-1.5 rounded hover:bg-red-50 text-[var(--color-ink-sub)] hover:text-red-600 transition-colors"
                    title="Eliminar"
                  >
                    <Trash2 size={14} />
                  </button>
                </div>
              ))}
            </div>
          </div>
              )
            })}
        </>
      )}
    </div>
  )
}
