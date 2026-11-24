import { useEffect, useState } from 'react'
import { Tag, Phone } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import { Skeleton, EmptyState, Input, SectionHeader } from '../ui'
import { PromotionForm, PromotionRow, type Promotion, type PromoValues } from './promotions'

interface Props { restaurantId: string }

export default function PromotionsEditor({ restaurantId }: Props) {
  const [promos, setPromos] = useState<Promotion[]>([])
  const [loading, setLoading] = useState(true)
  const [editing, setEditing] = useState<Promotion | null>(null)
  const [msg, setMsg] = useState<{ type: 'ok' | 'err'; text: string } | null>(null)

  // Teléfono del negocio: lo usa el pedido por WhatsApp
  const [phone, setPhone] = useState('')
  const [phoneSaved, setPhoneSaved] = useState('')
  const [phoneBusy, setPhoneBusy] = useState(false)

  useEffect(() => {
    supabase.from('promotions').select('*').eq('restaurant_id', restaurantId).order('ends_at', { ascending: false })
      .then(({ data }) => { setPromos((data as Promotion[]) ?? []); setLoading(false) })
    supabase.from('restaurants').select('phone').eq('id', restaurantId).maybeSingle()
      .then(({ data }) => { const p = (data?.phone as string | null) ?? ''; setPhone(p); setPhoneSaved(p) })
  }, [restaurantId])

  async function savePhone() {
    const clean = phone.trim()
    if (clean && !/^(\+?593|0)9\d{8}$/.test(clean.replace(/[\s-]/g, ''))) {
      setMsg({ type: 'err', text: 'Escribe un celular de Ecuador válido, por ejemplo 0991234567.' })
      return
    }
    setPhoneBusy(true)
    const { error } = await supabase.from('restaurants').update({ phone: clean || null }).eq('id', restaurantId)
    setPhoneBusy(false)
    if (error) { setMsg({ type: 'err', text: 'No se pudo guardar el teléfono.' }); return }
    setPhoneSaved(clean)
    setMsg({ type: 'ok', text: clean ? 'Teléfono guardado.' : 'Teléfono eliminado.' })
  }

  async function create(v: PromoValues): Promise<string | null> {
    setMsg(null)
    const { data, error } = await supabase.from('promotions')
      .insert({ restaurant_id: restaurantId, ...v, is_active: true })
      .select().single()
    if (error || !data) return 'No se pudo crear la promoción. Revisa los datos e intenta de nuevo.'
    setPromos(p => [data as Promotion, ...p])
    setMsg({ type: 'ok', text: 'Promoción creada. Los clientes verán el descuento en el carrito.' })
    return null
  }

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
  }

  async function remove(p: Promotion) {
    if (!confirm(`¿Eliminar la promoción "${p.title}"?`)) return
    const { error } = await supabase.from('promotions').delete().eq('id', p.id)
    if (error) { setMsg({ type: 'err', text: 'No se pudo eliminar.' }); return }
    setPromos(list => list.filter(x => x.id !== p.id))
    if (editing?.id === p.id) setEditing(null)
  }

  return (
    <div className="space-y-6">
      <SectionHeader
        title="Promociones"
        description="El descuento se aplica solo en los pedidos hechos desde la app y lo asume tu negocio."
      />

      {msg && (
        <div role="status" className={`rounded-lg px-4 py-2 text-sm ${msg.type === 'ok' ? 'bg-emerald-50 text-emerald-800' : 'bg-red-50 text-red-700'}`}>
          {msg.text}
        </div>
      )}

      {editing ? (
        <PromotionForm key={editing.id} initial={editing} onSubmit={update} onCancel={() => setEditing(null)} />
      ) : (
        <PromotionForm key="nueva" onSubmit={create} />
      )}

      {loading ? (
        <Skeleton className="h-24 w-full" />
      ) : promos.length === 0 ? (
        <EmptyState icon={<Tag size={20} />} title="Sin promociones" description="Crea la primera para que aparezca en el inicio de la app." />
      ) : (
        <ul className="space-y-3">
          {promos.map(p => (
            <PromotionRow key={p.id} promo={p} onEdit={setEditing} onToggle={toggle} onDelete={remove} />
          ))}
        </ul>
      )}

      <div className="card p-4 space-y-2">
        <p className="font-semibold text-sm flex items-center gap-2"><Phone size={16} /> Celular para pedidos por WhatsApp</p>
        <p className="text-xs text-[var(--color-ink-muted)]">
          Los clientes pueden enviarte su carrito por WhatsApp. No está disponible para licorerías ni farmacias.
        </p>
        <div className="flex gap-2">
          <Input value={phone} onChange={e => setPhone(e.target.value)} placeholder="0991234567" inputMode="tel" aria-label="Celular del negocio" />
          <button type="button" onClick={savePhone} disabled={phoneBusy || phone.trim() === phoneSaved} className="btn-primary disabled:opacity-50">
            Guardar
          </button>
        </div>
      </div>
    </div>
  )
}
