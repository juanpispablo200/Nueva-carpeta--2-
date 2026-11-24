import { useState, useEffect } from 'react'
import { Pencil, Search, Star, Store, UserPlus, UtensilsCrossed, X } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import type { BusinessType, Restaurant } from '../../lib/types'
import { BUSINESS_LABEL, BUSINESS_TYPES } from '../../lib/types'
import { StatusBadge, Skeleton, EmptyState, Input, SectionHeader } from '../ui'
import CreateRestaurantModal from './CreateRestaurantModal'
import CreateRestaurantUserModal from './CreateRestaurantUserModal'
import MenuEditor from '../restaurant/MenuEditor'
import { useToast } from '../common/ToastContext'

type TypeFilter = 'todos' | BusinessType

export default function RestaurantsTable() {
  const [restaurants, setRestaurants]         = useState<Restaurant[]>([])
  const [loading, setLoading]                 = useState(true)
  const [search, setSearch]                   = useState('')
  const [typeFilter, setTypeFilter]           = useState<TypeFilter>('todos')
  const [showModal, setShowModal]             = useState(false)
  const [editingBusiness, setEditingBusiness] = useState<Restaurant | null>(null)
  const [menuModal, setMenuModal]             = useState<Restaurant | null>(null)
  const [userModal, setUserModal]             = useState<Restaurant | null>(null)
  const toast = useToast()

  function load() {
    setLoading(true)
    supabase.from('restaurants').select('*').order('name')
      .then(({ data, error }) => {
        if (error) toast.error('No se pudieron cargar los negocios')
        setRestaurants((data as Restaurant[]) ?? [])
        setLoading(false)
      })
  }

  useEffect(() => { load() }, [])

  async function toggleActive(r: Restaurant) {
    const next = r.is_active === false
    const { error } = await supabase.from('restaurants').update({ is_active: next }).eq('id', r.id)
    if (error) {
      toast.error('No se pudo actualizar el estado: ' + error.message)
      return
    }
    setRestaurants(prev => prev.map(x => x.id === r.id ? { ...x, is_active: next } : x))
    toast.success(next ? `${r.name} activado` : `${r.name} desactivado`)
  }

  async function toggleOpen(r: Restaurant) {
    const { error } = await supabase.from('restaurants').update({ is_open: !r.is_open }).eq('id', r.id)
    if (error) {
      toast.error('No se pudo actualizar disponibilidad: ' + error.message)
      return
    }
    setRestaurants(prev => prev.map(x => x.id === r.id ? { ...x, is_open: !x.is_open } : x))
  }

  const countByType = (type: BusinessType) =>
    restaurants.filter(r => (r.business_type ?? 'restaurante') === type).length

  const filtered = restaurants.filter(r => {
    const matchesType = typeFilter === 'todos' || (r.business_type ?? 'restaurante') === typeFilter
    const q = search.trim().toLowerCase()
    const matchesQuery =
      !q ||
      r.name.toLowerCase().includes(q) ||
      r.category.toLowerCase().includes(q) ||
      (r.permit_number ?? '').toLowerCase().includes(q)
    return matchesType && matchesQuery
  })

  return (
    <div className="animate-in">
      <SectionHeader title={`Negocios${restaurants.length ? ` (${restaurants.length})` : ''}`}>
        <div className="flex items-center gap-3">
          <div className="relative w-full sm:w-56">
            <Search size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-[var(--color-ink-sub)]" />
            <Input value={search} onChange={e => setSearch(e.target.value)}
              placeholder="Buscar…" aria-label="Buscar negocios" className="pl-8" />
          </div>
          <button onClick={() => { setEditingBusiness(null); setShowModal(true) }} className="btn-primary shrink-0">
            <Store size={15} /> Nuevo
          </button>
        </div>
      </SectionHeader>

      {/* Filtros por tipo de negocio */}
      <div className="flex flex-wrap gap-2 mb-4">
        <button
          onClick={() => setTypeFilter('todos')}
          className={`px-3 py-1.5 rounded-[var(--radius-full)] text-xs font-semibold transition-colors ${
            typeFilter === 'todos'
              ? 'bg-[var(--color-brand-700)] text-white'
              : 'bg-[var(--color-surface)] text-[var(--color-ink-muted)] border border-[var(--color-border)] hover:text-[var(--color-ink)]'
          }`}
        >
          Todos ({restaurants.length})
        </button>
        {BUSINESS_TYPES.map(bt => (
          <button
            key={bt.key}
            onClick={() => setTypeFilter(bt.key)}
            className={`px-3 py-1.5 rounded-[var(--radius-full)] text-xs font-semibold transition-colors ${
              typeFilter === bt.key
                ? 'bg-[var(--color-brand-700)] text-white'
                : 'bg-[var(--color-surface)] text-[var(--color-ink-muted)] border border-[var(--color-border)] hover:text-[var(--color-ink)]'
            }`}
          >
            {bt.label} ({countByType(bt.key)})
          </button>
        ))}
      </div>

      <div className="card overflow-hidden">
        {loading ? (
          <div className="p-5 space-y-3">
            {Array(5).fill(0).map((_, i) => <Skeleton key={i} className="h-12 w-full" />)}
          </div>
        ) : filtered.length === 0 ? (
          <EmptyState icon={<Store size={20}/>} title="Sin negocios"
            description={typeFilter === 'todos' ? 'Crea el primer negocio usando el botón Nuevo.' : 'No hay negocios que coincidan con este filtro.'}
            action={<button onClick={() => { setEditingBusiness(null); setShowModal(true) }} className="btn-primary"><Store size={15}/> Crear negocio</button>}
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-[var(--color-border)] bg-[var(--color-bg)]">
                  {['Negocio','Categoría y Permiso','Rating','Estado','Pedidos','Acciones'].map(h => (
                    <th key={h} className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide">{h}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {filtered.map(r => (
                  <tr key={r.id} className="border-b border-[var(--color-border)] last:border-0 hover:bg-[var(--color-bg)] transition-colors">
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-3">
                        {r.logo_url ? (
                          <img src={r.logo_url} alt="" className="w-10 h-10 rounded-[var(--radius-md)] object-cover shrink-0 border border-[var(--color-border)]" />
                        ) : (
                          <div className="w-10 h-10 rounded-[var(--radius-md)] bg-[var(--color-brand-100)] text-[var(--color-brand-700)] flex items-center justify-center font-bold shrink-0">
                            {r.name[0]}
                          </div>
                        )}
                        <div>
                          <p className="font-semibold text-[var(--color-ink)]">{r.name}</p>
                          <p className="text-xs text-[var(--color-ink-sub)]">
                            {r.delivery_time} · Mín. ${(r.min_order ?? 0).toFixed(2)}
                            {r.phone ? ` · ${r.phone}` : ''}
                          </p>
                          {r.owner_id && (
                            <p className="text-xs text-emerald-700 font-medium">Con usuario vinculado</p>
                          )}
                        </div>
                      </div>
                    </td>
                    <td className="px-4 py-3 text-[var(--color-ink-muted)]">
                      <span className="font-semibold text-[var(--color-ink)]">{BUSINESS_LABEL[r.business_type ?? 'restaurante']}</span>
                      <span className="block text-xs">{r.category}</span>
                      {r.permit_number && <span className="block text-xs text-[var(--color-ink-sub)]">Permiso: {r.permit_number}</span>}
                      {r.is_active === false && <span className="block text-xs font-semibold text-red-600">Desactivado</span>}
                    </td>
                    <td className="px-4 py-3">
                      <span className="inline-flex items-center gap-1 font-semibold text-[var(--color-ink)]">
                        <Star size={14} className="text-amber-500" />
                        {r.rating ?? 0}
                      </span>
                    </td>
                    <td className="px-4 py-3"><StatusBadge status={r.is_open ? 'open' : 'closed'} /></td>
                    <td className="px-4 py-3">
                      <label className="inline-flex items-center gap-3 cursor-pointer">
                        <input type="checkbox" checked={r.is_open} onChange={() => toggleOpen(r)}
                          className="sr-only peer" aria-label={`${r.is_open ? 'Pausar' : 'Activar'} ${r.name}`} />
                        <span className="relative w-10 h-6 rounded-full bg-[var(--color-border)] transition-colors peer-checked:bg-[var(--color-brand-700)] after:content-[''] after:absolute after:top-1 after:left-1 after:w-4 after:h-4 after:rounded-full after:bg-white after:transition-transform peer-checked:after:translate-x-4" />
                      </label>
                    </td>
                    <td className="px-4 py-3 space-y-1">
                      <button onClick={() => setMenuModal(r)}
                        className="flex items-center gap-1.5 text-xs font-medium text-[var(--color-brand-700)] hover:underline whitespace-nowrap">
                        <UtensilsCrossed size={13} />
                        Catálogo / Menú
                      </button>
                      <button onClick={() => { setEditingBusiness(r); setShowModal(true) }}
                        className="flex items-center gap-1.5 text-xs font-medium text-[var(--color-brand-700)] hover:underline whitespace-nowrap">
                        <Pencil size={13} />
                        Editar negocio
                      </button>
                      <button onClick={() => setUserModal(r)}
                        className="flex items-center gap-1.5 text-xs font-medium text-[var(--color-ink-muted)] hover:text-[var(--color-ink)] hover:underline whitespace-nowrap">
                        <UserPlus size={13} />
                        {r.owner_id ? 'Cambiar usuario' : 'Crear usuario'}
                      </button>
                      <button onClick={() => toggleActive(r)}
                        className="block text-xs font-medium text-[var(--color-ink-muted)] hover:underline whitespace-nowrap">
                        {r.is_active === false ? 'Activar negocio' : 'Desactivar negocio'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {showModal && (
        <CreateRestaurantModal
          initial={editingBusiness}
          onClose={() => { setShowModal(false); setEditingBusiness(null) }}
          onSuccess={() => {
            load()
            toast.success(editingBusiness ? 'Negocio actualizado' : 'Negocio creado')
          }}
        />
      )}

      {menuModal && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <div className="bg-[var(--color-surface)] border border-[var(--color-border)] rounded-[var(--radius-lg)] shadow-xl w-full max-w-3xl max-h-[90vh] flex flex-col overflow-hidden animate-in">
            <div className="px-5 py-3.5 border-b border-[var(--color-border)] flex items-center justify-between">
              <div>
                <h2 className="font-display font-bold text-base text-[var(--color-ink)]">
                  Catálogo de {menuModal.name}
                </h2>
                <p className="text-xs text-[var(--color-ink-sub)]">
                  {BUSINESS_LABEL[menuModal.business_type ?? 'restaurante']} · {menuModal.category}
                </p>
              </div>
              <button
                onClick={() => setMenuModal(null)}
                className="btn-ghost p-1.5"
                aria-label="Cerrar catálogo"
              >
                <X size={18} />
              </button>
            </div>
            <div className="p-5 overflow-y-auto">
              <MenuEditor restaurantId={menuModal.id} />
            </div>
          </div>
        </div>
      )}

      {userModal && (
        <CreateRestaurantUserModal
          restaurantId={userModal.id}
          restaurantName={userModal.name}
          onClose={() => setUserModal(null)}
          onSuccess={() => { load(); toast.success(`Usuario creado para ${userModal!.name}`) }}
        />
      )}
    </div>
  )
}
