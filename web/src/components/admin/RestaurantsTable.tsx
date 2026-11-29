import { useState, useEffect, useMemo } from 'react'
import {
  ArrowDown, ArrowUp, ArrowUpDown, Pencil, Power, Search,
  Star, Store, Trash2, UserPlus, UtensilsCrossed, X,
} from 'lucide-react'
import { supabase } from '../../lib/supabase'
import type { BusinessType, Restaurant } from '../../lib/types'
import { BUSINESS_LABEL, BUSINESS_TYPES } from '../../lib/types'
import { StatusBadge, Skeleton, EmptyState, Input, SectionHeader } from '../ui'
import CreateRestaurantModal from './CreateRestaurantModal'
import CreateRestaurantUserModal from './CreateRestaurantUserModal'
import MenuEditor from '../restaurant/MenuEditor'
import ConfirmModal from '../common/ConfirmModal'
import RowActionsMenu from '../common/RowActionsMenu'
import { useToast } from '../common/ToastContext'

type TypeFilter = 'todos' | BusinessType
type SortField = 'name' | 'rating' | 'status'
type SortDir = 'asc' | 'desc'

const PAGE_SIZE = 10

export default function RestaurantsTable() {
  const [restaurants, setRestaurants]         = useState<Restaurant[]>([])
  const [loading, setLoading]                 = useState(true)
  const [search, setSearch]                   = useState('')
  const [typeFilter, setTypeFilter]           = useState<TypeFilter>('todos')
  const [sortField, setSortField]             = useState<SortField>('name')
  const [sortDir, setSortDir]                 = useState<SortDir>('asc')
  const [page, setPage]                       = useState(0)

  const [showModal, setShowModal]             = useState(false)
  const [editingBusiness, setEditingBusiness] = useState<Restaurant | null>(null)
  const [menuModal, setMenuModal]             = useState<Restaurant | null>(null)
  const [userModal, setUserModal]             = useState<Restaurant | null>(null)
  const [deleteTarget, setDeleteTarget]       = useState<Restaurant | null>(null)
  const [deleting, setDeleting]               = useState(false)

  const toast = useToast()

  async function load() {
    setLoading(true)
    const { data, error } = await supabase
      .from('restaurants')
      .select('*')
      .is('deleted_at', null)
      .order('name')

    if (error && error.message?.includes('deleted_at')) {
      // Fallback si aún no se aplicó la migración deleted_at
      const fallback = await supabase.from('restaurants').select('*').order('name')
      if (fallback.error) toast.error('No se pudieron cargar los negocios')
      setRestaurants((fallback.data as Restaurant[]) ?? [])
    } else {
      if (error) toast.error('No se pudieron cargar los negocios')
      setRestaurants((data as Restaurant[]) ?? [])
    }
    setLoading(false)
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
    const nextOpen = !r.is_open
    const { error } = await supabase.from('restaurants').update({ is_open: nextOpen }).eq('id', r.id)
    if (error) {
      toast.error('No se pudo actualizar disponibilidad: ' + error.message)
      return
    }
    setRestaurants(prev => prev.map(x => x.id === r.id ? { ...x, is_open: nextOpen } : x))
    toast.success(nextOpen ? `${r.name} recibiendo pedidos` : `${r.name} pausado`)
  }

  async function handleConfirmDelete() {
    if (!deleteTarget) return
    setDeleting(true)
    try {
      const { data, error } = await supabase.rpc('admin_delete_restaurant', {
        p_restaurant_id: deleteTarget.id,
      })
      if (error) throw error

      const res = data as { mode?: string; restaurant_name?: string } | null
      setRestaurants(prev => prev.filter(x => x.id !== deleteTarget.id))
      if (res?.mode === 'soft_deleted') {
        toast.success(`${deleteTarget.name} archivado (se conservaron sus pedidos históricos)`)
      } else {
        toast.success(`${deleteTarget.name} eliminado correctamente`)
      }
      setDeleteTarget(null)
    } catch (err: unknown) {
      const msg =
        err instanceof Error
          ? err.message
          : typeof err === 'object' && err !== null && 'message' in err
            ? String((err as { message: unknown }).message)
            : 'No se pudo eliminar el negocio'
      toast.error(msg)
    } finally {
      setDeleting(false)
    }
  }

  function handleSort(field: SortField) {
    if (sortField === field) {
      setSortDir(d => (d === 'asc' ? 'desc' : 'asc'))
    } else {
      setSortField(field)
      setSortDir('asc')
    }
    setPage(0)
  }

  const countByType = (type: BusinessType) =>
    restaurants.filter(r => (r.business_type ?? 'restaurante') === type).length

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase()
    const list = restaurants.filter(r => {
      const matchesType = typeFilter === 'todos' || (r.business_type ?? 'restaurante') === typeFilter
      const matchesQuery =
        !q ||
        r.name.toLowerCase().includes(q) ||
        r.category.toLowerCase().includes(q) ||
        (r.permit_number ?? '').toLowerCase().includes(q) ||
        (r.phone ?? '').toLowerCase().includes(q)
      return matchesType && matchesQuery
    })

    return [...list].sort((a, b) => {
      const dir = sortDir === 'asc' ? 1 : -1
      if (sortField === 'name') return a.name.localeCompare(b.name) * dir
      if (sortField === 'rating') return ((a.rating ?? 0) - (b.rating ?? 0)) * dir
      const statusA = a.is_active === false ? 0 : a.is_open ? 2 : 1
      const statusB = b.is_active === false ? 0 : b.is_open ? 2 : 1
      return (statusA - statusB) * dir
    })
  }, [restaurants, search, typeFilter, sortField, sortDir])

  const pages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE))
  const safePage = Math.min(page, pages - 1)
  const paginated = filtered.slice(safePage * PAGE_SIZE, (safePage + 1) * PAGE_SIZE)

  function SortIcon({ field }: { field: SortField }) {
    if (sortField !== field) return <ArrowUpDown size={13} className="opacity-40" />
    return sortDir === 'asc' ? <ArrowUp size={13} /> : <ArrowDown size={13} />
  }

  function getBusinessStatus(r: Restaurant) {
    if (r.is_active === false) return 'inactive'
    return r.is_open ? 'open' : 'closed'
  }

  function getRowActions(r: Restaurant) {
    return [
      {
        label: r.owner_id ? 'Cambiar usuario' : 'Crear usuario',
        icon: <UserPlus size={14} />,
        onClick: () => setUserModal(r),
      },
      {
        label: r.is_active === false ? 'Activar negocio' : 'Desactivar negocio',
        icon: <Power size={14} />,
        onClick: () => toggleActive(r),
      },
      {
        label: 'Eliminar negocio',
        icon: <Trash2 size={14} />,
        onClick: () => setDeleteTarget(r),
        danger: true,
        dividerBefore: true,
      },
    ]
  }

  return (
    <div className="animate-in space-y-4">
      <SectionHeader title={`Negocios${restaurants.length ? ` (${restaurants.length})` : ''}`}>
        <button
          onClick={() => { setEditingBusiness(null); setShowModal(true) }}
          className="btn-primary shrink-0 rounded-lg"
        >
          <Store size={15} /> Nuevo negocio
        </button>
      </SectionHeader>

      {/* Barra superior: Buscador + Chips alineados */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3">
        <div className="flex flex-wrap items-center gap-1.5">
          <button
            onClick={() => { setTypeFilter('todos'); setPage(0) }}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-[var(--color-brand-700)] ${
              typeFilter === 'todos'
                ? 'bg-[var(--color-brand-700)] text-white shadow-xs'
                : 'bg-[var(--color-surface)] text-[var(--color-ink-muted)] border border-[var(--color-border)] hover:text-[var(--color-ink)]'
            }`}
          >
            Todos ({restaurants.length})
          </button>
          {BUSINESS_TYPES.map(bt => (
            <button
              key={bt.key}
              onClick={() => { setTypeFilter(bt.key); setPage(0) }}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-[var(--color-brand-700)] ${
                typeFilter === bt.key
                  ? 'bg-[var(--color-brand-700)] text-white shadow-xs'
                  : 'bg-[var(--color-surface)] text-[var(--color-ink-muted)] border border-[var(--color-border)] hover:text-[var(--color-ink)]'
              }`}
            >
              {bt.label} ({countByType(bt.key)})
            </button>
          ))}
        </div>

        <div className="relative w-full lg:w-72 shrink-0">
          <Search size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-[var(--color-ink-sub)]" />
          <Input
            value={search}
            onChange={e => { setSearch(e.target.value); setPage(0) }}
            placeholder="Buscar negocio, categoría, permiso…"
            aria-label="Buscar negocios"
            className="pl-9 pr-8 h-9 text-sm rounded-lg"
          />
          {search && (
            <button
              type="button"
              onClick={() => { setSearch(''); setPage(0) }}
              aria-label="Limpiar búsqueda"
              className="absolute right-2.5 top-1/2 -translate-y-1/2 text-[var(--color-ink-sub)] hover:text-[var(--color-ink)]"
            >
              <X size={14} />
            </button>
          )}
        </div>
      </div>

      {/* Tabla / Cards */}
      <div className="card overflow-hidden">
        {loading ? (
          <div className="p-5 space-y-3">
            {Array(5).fill(0).map((_, i) => <Skeleton key={i} className="h-12 w-full" />)}
          </div>
        ) : filtered.length === 0 ? (
          <EmptyState
            icon={<Store size={22} />}
            title="Sin negocios"
            description={
              search || typeFilter !== 'todos'
                ? 'No hay negocios que coincidan con tu búsqueda o filtro.'
                : 'Crea el primer negocio usando el botón Nuevo negocio.'
            }
            action={
              search || typeFilter !== 'todos' ? (
                <button
                  onClick={() => { setSearch(''); setTypeFilter('todos'); setPage(0) }}
                  className="btn-ghost text-xs"
                >
                  Limpiar filtros
                </button>
              ) : (
                <button
                  onClick={() => { setEditingBusiness(null); setShowModal(true) }}
                  className="btn-primary"
                >
                  <Store size={15} /> Crear negocio
                </button>
              )
            }
          />
        ) : (
          <>
            {/* Vista desktop */}
            <div className="hidden md:block overflow-x-auto max-h-[68vh]">
              <table className="w-full text-sm border-collapse">
                <thead className="sticky top-0 z-10 bg-[var(--color-surface-subtle)] border-b border-[var(--color-border)]">
                  <tr>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-muted)] uppercase tracking-wider">
                      <button
                        type="button"
                        onClick={() => handleSort('name')}
                        className="inline-flex items-center gap-1.5 hover:text-[var(--color-ink)]"
                      >
                        Negocio <SortIcon field="name" />
                      </button>
                    </th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-muted)] uppercase tracking-wider">
                      Categoría y Permiso
                    </th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-muted)] uppercase tracking-wider">
                      <button
                        type="button"
                        onClick={() => handleSort('rating')}
                        className="inline-flex items-center gap-1.5 hover:text-[var(--color-ink)]"
                      >
                        Rating <SortIcon field="rating" />
                      </button>
                    </th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-muted)] uppercase tracking-wider">
                      <button
                        type="button"
                        onClick={() => handleSort('status')}
                        className="inline-flex items-center gap-1.5 hover:text-[var(--color-ink)]"
                      >
                        Estado <SortIcon field="status" />
                      </button>
                    </th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-muted)] uppercase tracking-wider">
                      Pedidos
                    </th>
                    <th className="text-right px-4 py-3 text-xs font-semibold text-[var(--color-ink-muted)] uppercase tracking-wider">
                      Acciones
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[var(--color-border)]">
                  {paginated.map(r => (
                    <tr key={r.id} className="h-14 hover:bg-[var(--color-surface-subtle)] transition-colors">
                      <td className="px-4 py-2.5">
                        <div className="flex items-center gap-3">
                          {r.logo_url ? (
                            <img
                              src={r.logo_url}
                              alt=""
                              className="w-9 h-9 rounded-lg object-cover shrink-0 border border-[var(--color-border)]"
                            />
                          ) : (
                            <div className="w-9 h-9 rounded-lg bg-[var(--color-brand-100)] text-[var(--color-brand-700)] flex items-center justify-center font-bold text-sm shrink-0">
                              {r.name[0]?.toUpperCase() ?? 'N'}
                            </div>
                          )}
                          <div className="min-w-0">
                            <p className="font-semibold text-[var(--color-ink)] truncate">{r.name}</p>
                            <p className="text-xs text-[var(--color-ink-sub)] truncate">
                              {r.delivery_time} · Mín. ${(r.min_order ?? 0).toFixed(2)}
                              {r.phone ? ` · ${r.phone}` : ''}
                            </p>
                          </div>
                        </div>
                      </td>

                      <td className="px-4 py-2.5">
                        <span className="font-medium text-[var(--color-ink)] block text-sm">
                          {BUSINESS_LABEL[r.business_type ?? 'restaurante']}
                        </span>
                        <span className="block text-xs text-[var(--color-ink-muted)]">{r.category}</span>
                        {r.permit_number && (
                          <span className="block text-xs text-[var(--color-ink-sub)]">Permiso: {r.permit_number}</span>
                        )}
                      </td>

                      <td className="px-4 py-2.5">
                        <span className="inline-flex items-center gap-1 font-semibold text-[var(--color-ink)]">
                          <Star size={14} className="text-amber-500 fill-amber-400" />
                          {r.rating ?? 0}
                        </span>
                      </td>

                      <td className="px-4 py-2.5">
                        <StatusBadge status={getBusinessStatus(r)} />
                      </td>

                      <td className="px-4 py-2.5">
                        <label className="inline-flex items-center gap-2.5 cursor-pointer select-none">
                          <input
                            type="checkbox"
                            checked={r.is_open}
                            onChange={() => toggleOpen(r)}
                            className="sr-only peer"
                            aria-label={`${r.is_open ? 'Pausar' : 'Activar'} pedidos de ${r.name}`}
                          />
                          <span className="relative w-9 h-5 rounded-full bg-[var(--color-border)] transition-colors peer-checked:bg-[var(--color-brand-700)] peer-focus-visible:ring-2 peer-focus-visible:ring-[var(--color-brand-700)] after:content-[''] after:absolute after:top-0.5 after:left-0.5 after:w-4 after:h-4 after:rounded-full after:bg-white after:shadow-xs after:transition-transform peer-checked:after:translate-x-4" />
                          <span className={`text-xs font-medium ${r.is_open ? 'text-emerald-700' : 'text-[var(--color-ink-sub)]'}`}>
                            {r.is_open ? 'Recibiendo' : 'Pausado'}
                          </span>
                        </label>
                      </td>

                      <td className="px-4 py-2.5">
                        <div className="flex items-center justify-end gap-1.5">
                          <button
                            type="button"
                            onClick={() => setMenuModal(r)}
                            aria-label={`Abrir catálogo de ${r.name}`}
                            className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-xs font-medium border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-ink)] hover:bg-[var(--color-bg)] focus-visible:outline-2 focus-visible:outline-[var(--color-brand-700)] transition-colors"
                          >
                            <UtensilsCrossed size={13} />
                            Catálogo
                          </button>
                          <button
                            type="button"
                            onClick={() => { setEditingBusiness(r); setShowModal(true) }}
                            aria-label={`Editar ${r.name}`}
                            className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-xs font-medium border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-ink)] hover:bg-[var(--color-bg)] focus-visible:outline-2 focus-visible:outline-[var(--color-brand-700)] transition-colors"
                          >
                            <Pencil size={13} />
                            Editar
                          </button>
                          <RowActionsMenu
                            ariaLabel={`Más acciones para ${r.name}`}
                            items={getRowActions(r)}
                          />
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Vista móvil (tarjetas) */}
            <div className="md:hidden divide-y divide-[var(--color-border)]">
              {paginated.map(r => (
                <div key={r.id} className="p-4 space-y-3">
                  <div className="flex items-start justify-between gap-3">
                    <div className="flex items-center gap-3 min-w-0">
                      {r.logo_url ? (
                        <img src={r.logo_url} alt="" className="w-10 h-10 rounded-lg object-cover shrink-0 border border-[var(--color-border)]" />
                      ) : (
                        <div className="w-10 h-10 rounded-lg bg-[var(--color-brand-100)] text-[var(--color-brand-700)] flex items-center justify-center font-bold shrink-0">
                          {r.name[0]?.toUpperCase() ?? 'N'}
                        </div>
                      )}
                      <div className="min-w-0">
                        <p className="font-semibold text-[var(--color-ink)] truncate">{r.name}</p>
                        <p className="text-xs text-[var(--color-ink-muted)] truncate">
                          {BUSINESS_LABEL[r.business_type ?? 'restaurante']} · {r.category}
                        </p>
                      </div>
                    </div>
                    <StatusBadge status={getBusinessStatus(r)} />
                  </div>

                  <div className="flex items-center justify-between text-xs text-[var(--color-ink-muted)]">
                    <span className="inline-flex items-center gap-1 font-semibold text-[var(--color-ink)]">
                      <Star size={13} className="text-amber-500 fill-amber-400" /> {r.rating ?? 0}
                    </span>
                    <label className="inline-flex items-center gap-2 cursor-pointer">
                      <input
                        type="checkbox"
                        checked={r.is_open}
                        onChange={() => toggleOpen(r)}
                        className="sr-only peer"
                        aria-label={`${r.is_open ? 'Pausar' : 'Activar'} pedidos de ${r.name}`}
                      />
                      <span className="relative w-9 h-5 rounded-full bg-[var(--color-border)] transition-colors peer-checked:bg-[var(--color-brand-700)] after:content-[''] after:absolute after:top-0.5 after:left-0.5 after:w-4 after:h-4 after:rounded-full after:bg-white after:transition-transform peer-checked:after:translate-x-4" />
                      <span className="font-medium">{r.is_open ? 'Recibiendo' : 'Pausado'}</span>
                    </label>
                  </div>

                  <div className="flex items-center gap-2 pt-1">
                    <button
                      type="button"
                      onClick={() => setMenuModal(r)}
                      className="btn-ghost flex-1 justify-center py-1.5 text-xs"
                    >
                      <UtensilsCrossed size={13} /> Catálogo
                    </button>
                    <button
                      type="button"
                      onClick={() => { setEditingBusiness(r); setShowModal(true) }}
                      className="btn-ghost flex-1 justify-center py-1.5 text-xs"
                    >
                      <Pencil size={13} /> Editar
                    </button>
                    <RowActionsMenu
                      ariaLabel={`Más acciones para ${r.name}`}
                      items={getRowActions(r)}
                    />
                  </div>
                </div>
              ))}
            </div>

            {/* Paginación */}
            {pages > 1 && (
              <div className="flex items-center justify-between px-4 py-3 border-t border-[var(--color-border)] bg-[var(--color-surface-subtle)]">
                <p className="text-xs text-[var(--color-ink-muted)]">
                  Mostrando {safePage * PAGE_SIZE + 1}–{Math.min((safePage + 1) * PAGE_SIZE, filtered.length)} de {filtered.length}
                </p>
                <div className="flex gap-1.5">
                  <button
                    disabled={safePage === 0}
                    onClick={() => setPage(p => Math.max(0, p - 1))}
                    className="btn-ghost py-1 px-2.5 text-xs disabled:opacity-40"
                  >
                    ← Anterior
                  </button>
                  <button
                    disabled={safePage >= pages - 1}
                    onClick={() => setPage(p => Math.min(pages - 1, p + 1))}
                    className="btn-ghost py-1 px-2.5 text-xs disabled:opacity-40"
                  >
                    Siguiente →
                  </button>
                </div>
              </div>
            )}
          </>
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
        <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-[var(--color-surface)] border border-[var(--color-border)] rounded-xl shadow-xl w-full max-w-3xl max-h-[90vh] flex flex-col overflow-hidden animate-in">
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

      {deleteTarget && (
        <ConfirmModal
          title={`¿Eliminar ${deleteTarget.name}?`}
          description={`¿Eliminar ${deleteTarget.name}? Se borrarán su catálogo/menú y su usuario vinculado. Esta acción no se puede deshacer.`}
          confirmLabel="Eliminar negocio"
          danger
          loading={deleting}
          onConfirm={handleConfirmDelete}
          onCancel={() => !deleting && setDeleteTarget(null)}
        />
      )}
    </div>
  )
}
