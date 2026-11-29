import { useCallback, useEffect, useRef, useState } from 'react'
import {
  ArrowDown, ArrowUp, ArrowUpDown, Check, ChevronDown,
  Copy, RefreshCw, Search, Trash2, Users, X,
} from 'lucide-react'
import { supabase } from '../../lib/supabase'
import type { Profile } from '../../lib/types'
import { StatusBadge, Skeleton, EmptyState, Input, SectionHeader } from '../ui'
import ConfirmModal from '../common/ConfirmModal'
import { useToast } from '../common/ToastContext'

const PAGE = 15
const DEBOUNCE_MS = 300

type RoleFilter = 'todos' | Profile['role']
type SortField = 'created_at' | 'full_name' | 'role'
type SortDir = 'asc' | 'desc'

const ROLE_FILTERS: { key: RoleFilter; label: string }[] = [
  { key: 'todos',      label: 'Todos' },
  { key: 'customer',   label: 'Clientes' },
  { key: 'restaurant', label: 'Negocios' },
  { key: 'repartidor', label: 'Repartidores' },
  { key: 'admin',      label: 'Admin' },
]

const ROLE_OPTIONS: { value: Profile['role']; label: string }[] = [
  { value: 'customer',   label: 'Cliente' },
  { value: 'restaurant', label: 'Negocio' },
  { value: 'repartidor', label: 'Repartidor' },
  { value: 'admin',      label: 'Admin' },
]

function RoleDropdown({
  value,
  disabled,
  ariaLabel,
  onChange,
}: {
  value: Profile['role']
  disabled?: boolean
  ariaLabel: string
  onChange: (role: Profile['role']) => void
}) {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return
    const onOutside = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setOpen(false)
    }
    const onEsc = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false)
    }
    document.addEventListener('mousedown', onOutside)
    window.addEventListener('keydown', onEsc)
    return () => {
      document.removeEventListener('mousedown', onOutside)
      window.removeEventListener('keydown', onEsc)
    }
  }, [open])

  const currentLabel = ROLE_OPTIONS.find(o => o.value === value)?.label ?? value

  return (
    <div ref={ref} className="relative inline-block">
      <button
        type="button"
        disabled={disabled}
        aria-label={ariaLabel}
        aria-expanded={open}
        aria-haspopup="listbox"
        onClick={() => setOpen(v => !v)}
        className="inline-flex items-center justify-between gap-2 min-w-[122px] px-3 py-1.5 rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] text-xs font-medium text-[var(--color-ink)] hover:bg-[var(--color-bg)] focus-visible:outline-2 focus-visible:outline-[var(--color-brand-700)] disabled:opacity-50 transition-colors"
      >
        <span>{currentLabel}</span>
        <ChevronDown size={13} className="text-[var(--color-ink-sub)]" />
      </button>

      {open && (
        <div
          role="listbox"
          className="absolute left-0 mt-1 w-36 rounded-xl bg-[var(--color-surface)] border border-[var(--color-border)] shadow-lg py-1 z-30 animate-in"
        >
          {ROLE_OPTIONS.map(opt => (
            <button
              key={opt.value}
              type="button"
              role="option"
              aria-selected={opt.value === value}
              onClick={() => {
                setOpen(false)
                if (opt.value !== value) onChange(opt.value)
              }}
              className={`w-full flex items-center justify-between px-3 py-1.5 text-xs text-left transition-colors ${
                opt.value === value
                  ? 'bg-[var(--color-brand-50)] text-[var(--color-brand-700)] font-semibold'
                  : 'text-[var(--color-ink)] hover:bg-[var(--color-bg)]'
              }`}
            >
              <span>{opt.label}</span>
              {opt.value === value && <Check size={12} />}
            </button>
          ))}
        </div>
      )}
    </div>
  )
}

export default function UsersTable() {
  const [users,       setUsers]       = useState<Profile[]>([])
  const [total,       setTotal]       = useState(0)
  const [loading,     setLoading]     = useState(true)
  const [searchInput, setSearchInput] = useState('')
  const [search,      setSearch]      = useState('')
  const [roleFilter,  setRoleFilter]  = useState<RoleFilter>('todos')
  const [sortField,   setSortField]   = useState<SortField>('created_at')
  const [sortDir,     setSortDir]     = useState<SortDir>('desc')
  const [page,        setPage]        = useState(0)
  const [saving,      setSaving]      = useState<string | null>(null)
  const [currentUid,  setCurrentUid]  = useState<string | null>(null)

  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set())
  const [copiedId,    setCopiedId]    = useState<string | null>(null)
  const [deleteTargets, setDeleteTargets] = useState<Profile[] | null>(null)
  const [deleting,    setDeleting]    = useState(false)

  const debounceRef = useRef<ReturnType<typeof setTimeout> | null>(null)
  const toast = useToast()

  useEffect(() => {
    supabase.auth.getUser().then(({ data }) => setCurrentUid(data.user?.id ?? null))
  }, [])

  const loadUsers = useCallback(async () => {
    setLoading(true)
    let q = supabase
      .from('profiles')
      .select('*', { count: 'exact' })
      .order(sortField, { ascending: sortDir === 'asc' })
      .range(page * PAGE, (page + 1) * PAGE - 1)

    if (roleFilter !== 'todos') q = q.eq('role', roleFilter)
    if (search.trim()) {
      const term = search.trim()
      q = q.or(`full_name.ilike.%${term}%,phone.ilike.%${term}%`)
    }

    const { data, count, error } = await q
    if (error) toast?.error?.('No se pudieron cargar los usuarios')
    setUsers((data as Profile[]) ?? [])
    setTotal(count ?? 0)
    setLoading(false)
  }, [page, roleFilter, search, sortField, sortDir, toast])

  useEffect(() => { loadUsers() }, [loadUsers])

  async function changeRole(id: string, role: Profile['role']) {
    if (currentUid === id && role !== 'admin') {
      toast?.error?.('No puedes cambiar tu propio rol de admin')
      return
    }
    setSaving(id)
    const { error } = await supabase.from('profiles').update({ role }).eq('id', id)
    if (error) {
      toast?.error?.('Error cambiando rol: ' + error.message)
    } else {
      setUsers(p => p.map(u => u.id === id ? { ...u, role } : u))
      toast?.success?.('Rol actualizado')
    }
    setSaving(null)
  }

  function handleSort(field: SortField) {
    if (sortField === field) {
      setSortDir(d => (d === 'asc' ? 'desc' : 'asc'))
    } else {
      setSortField(field)
      setSortDir(field === 'created_at' ? 'desc' : 'asc')
    }
    setPage(0)
  }

  function SortIcon({ field }: { field: SortField }) {
    if (sortField !== field) return <ArrowUpDown size={13} className="opacity-40" />
    return sortDir === 'asc' ? <ArrowUp size={13} /> : <ArrowDown size={13} />
  }

  function copyId(id: string) {
    navigator.clipboard?.writeText(id)
    setCopiedId(id)
    toast?.success?.('ID copiado al portapapeles')
    setTimeout(() => setCopiedId(prev => (prev === id ? null : prev)), 1800)
  }

  function toggleSelect(id: string) {
    setSelectedIds(prev => {
      const next = new Set(prev)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  }

  const selectableOnPage = users.filter(u => u.id !== currentUid)
  const allOnPageSelected =
    selectableOnPage.length > 0 && selectableOnPage.every(u => selectedIds.has(u.id))

  function toggleSelectAllOnPage() {
    setSelectedIds(prev => {
      const next = new Set(prev)
      if (allOnPageSelected) {
        selectableOnPage.forEach(u => next.delete(u.id))
      } else {
        selectableOnPage.forEach(u => next.add(u.id))
      }
      return next
    })
  }

  function requestDelete(targets: Profile[]) {
    if (targets.some(u => u.id === currentUid)) {
      toast?.error?.('No puedes eliminarte a ti mismo')
      return
    }
    setDeleteTargets(targets)
  }

  async function handleConfirmDelete() {
    if (!deleteTargets || deleteTargets.length === 0) return
    setDeleting(true)
    const ids = deleteTargets.map(u => u.id)
    try {
      const { error } = await supabase.rpc('admin_delete_users', { p_user_ids: ids })
      if (error) throw error

      const idSet = new Set(ids)
      setUsers(prev => prev.filter(u => !idSet.has(u.id)))
      setTotal(t => Math.max(0, t - ids.length))
      setSelectedIds(prev => {
        const next = new Set(prev)
        ids.forEach(id => next.delete(id))
        return next
      })
      toast?.success?.(
        ids.length === 1
          ? 'Usuario eliminado correctamente'
          : `${ids.length} usuarios eliminados correctamente`
      )
      setDeleteTargets(null)
    } catch (err: unknown) {
      const msg =
        err instanceof Error
          ? err.message
          : typeof err === 'object' && err !== null && 'message' in err
            ? String((err as { message: unknown }).message)
            : 'No se pudo eliminar'
      toast?.error?.(msg)
    } finally {
      setDeleting(false)
    }
  }

  const displayName = (u: Profile) => (u.full_name?.trim() ? u.full_name.trim() : 'Sin nombre')
  const displayPhone = (u: Profile) => (u.phone?.trim() ? u.phone.trim() : '—')
  const pages = Math.ceil(total / PAGE)

  return (
    <div className="animate-in space-y-4">
      <SectionHeader title={`Usuarios${total ? ` (${total})` : ''}`}>
        <button
          onClick={loadUsers}
          className="btn-ghost px-3 py-2 text-xs rounded-lg"
          title="Recargar lista"
          aria-label="Recargar lista de usuarios"
        >
          <RefreshCw size={14} /> Recargar
        </button>
      </SectionHeader>

      {/* Barra superior: Filtros por rol + Buscador */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3">
        <div className="flex flex-wrap items-center gap-1.5">
          {ROLE_FILTERS.map(f => (
            <button
              key={f.key}
              onClick={() => { setRoleFilter(f.key); setPage(0) }}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-[var(--color-brand-700)] ${
                roleFilter === f.key
                  ? 'bg-[var(--color-brand-700)] text-white shadow-xs'
                  : 'bg-[var(--color-surface)] text-[var(--color-ink-muted)] border border-[var(--color-border)] hover:text-[var(--color-ink)]'
              }`}
            >
              {f.label}
            </button>
          ))}
        </div>

        <div className="relative w-full lg:w-72 shrink-0">
          <Search size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-[var(--color-ink-sub)]" />
          <Input
            value={searchInput}
            onChange={e => {
              const v = e.target.value
              setSearchInput(v)
              if (debounceRef.current) clearTimeout(debounceRef.current)
              debounceRef.current = setTimeout(() => {
                setPage(0)
                setSearch(v)
              }, DEBOUNCE_MS)
            }}
            placeholder="Buscar nombre o teléfono…"
            aria-label="Buscar usuarios por nombre o teléfono"
            className="pl-9 pr-8 h-9 text-sm rounded-lg"
          />
          {searchInput && (
            <button
              type="button"
              onClick={() => { setSearchInput(''); setSearch(''); setPage(0) }}
              aria-label="Limpiar búsqueda"
              className="absolute right-2.5 top-1/2 -translate-y-1/2 text-[var(--color-ink-sub)] hover:text-[var(--color-ink)]"
            >
              <X size={14} />
            </button>
          )}
        </div>
      </div>

      {/* Barra de acciones masivas */}
      {selectedIds.size > 0 && (
        <div className="flex flex-wrap items-center justify-between gap-3 px-4 py-2.5 rounded-xl bg-red-50 border border-red-200 animate-in">
          <span className="text-xs font-semibold text-red-900">
            {selectedIds.size} {selectedIds.size === 1 ? 'usuario seleccionado' : 'usuarios seleccionados'}
          </span>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setSelectedIds(new Set())}
              className="btn-ghost py-1.5 px-3 text-xs bg-white"
            >
              Limpiar selección
            </button>
            <button
              type="button"
              onClick={() => {
                const targets = users.filter(u => selectedIds.has(u.id))
                if (targets.length > 0) requestDelete(targets)
              }}
              className="btn-danger py-1.5 px-3 text-xs"
            >
              <Trash2 size={13} /> Eliminar seleccionados
            </button>
          </div>
        </div>
      )}

      <div className="card overflow-hidden">
        {loading ? (
          <div className="p-5 space-y-3">
            {Array(5).fill(0).map((_, i) => <Skeleton key={i} className="h-12 w-full" />)}
          </div>
        ) : users.length === 0 ? (
          <EmptyState
            icon={<Users size={22} />}
            title="Sin usuarios"
            description="No hay usuarios que coincidan con la búsqueda o el filtro actual."
            action={
              (search || roleFilter !== 'todos') ? (
                <button
                  onClick={() => { setSearchInput(''); setSearch(''); setRoleFilter('todos'); setPage(0) }}
                  className="btn-ghost text-xs"
                >
                  Limpiar filtros
                </button>
              ) : undefined
            }
          />
        ) : (
          <>
            {/* Vista desktop */}
            <div className="hidden md:block overflow-x-auto max-h-[68vh]">
              <table className="w-full text-sm border-collapse">
                <thead className="sticky top-0 z-10 bg-[var(--color-surface-subtle)] border-b border-[var(--color-border)]">
                  <tr>
                    <th className="w-10 px-4 py-3 text-left">
                      <input
                        type="checkbox"
                        checked={allOnPageSelected}
                        onChange={toggleSelectAllOnPage}
                        aria-label="Seleccionar todos los usuarios de esta página"
                        className="w-4 h-4 rounded border-[var(--color-border)] accent-[var(--color-brand-700)] cursor-pointer"
                      />
                    </th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-muted)] uppercase tracking-wider">
                      <button
                        type="button"
                        onClick={() => handleSort('full_name')}
                        className="inline-flex items-center gap-1.5 hover:text-[var(--color-ink)]"
                      >
                        Usuario <SortIcon field="full_name" />
                      </button>
                    </th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-muted)] uppercase tracking-wider">
                      Teléfono / ID
                    </th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-muted)] uppercase tracking-wider">
                      <button
                        type="button"
                        onClick={() => handleSort('role')}
                        className="inline-flex items-center gap-1.5 hover:text-[var(--color-ink)]"
                      >
                        Rol <SortIcon field="role" />
                      </button>
                    </th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-muted)] uppercase tracking-wider">
                      Cambiar rol
                    </th>
                    <th className="text-right px-4 py-3 text-xs font-semibold text-[var(--color-ink-muted)] uppercase tracking-wider">
                      Acciones
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[var(--color-border)]">
                  {users.map(u => {
                    const name = displayName(u)
                    const isSelf = u.id === currentUid
                    const isSelected = selectedIds.has(u.id)

                    return (
                      <tr
                        key={u.id}
                        className={`h-14 transition-colors ${
                          isSelected ? 'bg-red-50/40' : 'hover:bg-[var(--color-surface-subtle)]'
                        }`}
                      >
                        <td className="px-4 py-2.5">
                          <input
                            type="checkbox"
                            disabled={isSelf}
                            checked={isSelected}
                            onChange={() => toggleSelect(u.id)}
                            aria-label={`Seleccionar a ${name}`}
                            className="w-4 h-4 rounded border-[var(--color-border)] accent-[var(--color-brand-700)] cursor-pointer disabled:opacity-30"
                          />
                        </td>

                        <td className="px-4 py-2.5">
                          <div className="flex items-center gap-3">
                            <div className="w-9 h-9 rounded-full bg-[var(--color-brand-100)] text-[var(--color-brand-700)] flex items-center justify-center text-xs font-bold shrink-0">
                              {name[0].toUpperCase()}
                            </div>
                            <div className="min-w-0">
                              <span className="font-semibold text-[var(--color-ink)] block truncate">
                                {name}
                                {isSelf && (
                                  <span className="ml-1.5 text-[11px] font-medium text-[var(--color-brand-700)]">(Tú)</span>
                                )}
                              </span>
                              {!u.is_active && (
                                <span className="text-[11px] font-semibold text-red-600">Desactivado</span>
                              )}
                            </div>
                          </div>
                        </td>

                        <td className="px-4 py-2.5 text-xs text-[var(--color-ink-muted)]">
                          <span className="block font-medium text-[var(--color-ink)]">{displayPhone(u)}</span>
                          <button
                            type="button"
                            onClick={() => copyId(u.id)}
                            aria-label={`Copiar ID completo de ${name}`}
                            title="Copiar ID completo"
                            className="inline-flex items-center gap-1.5 font-mono text-[11px] text-[var(--color-ink-sub)] hover:text-[var(--color-brand-700)] transition-colors mt-0.5"
                          >
                            <span>{u.id}</span>
                            {copiedId === u.id
                              ? <Check size={12} className="text-emerald-600 shrink-0" />
                              : <Copy size={11} className="shrink-0" />
                            }
                          </button>
                        </td>

                        <td className="px-4 py-2.5">
                          <StatusBadge status={u.role} />
                        </td>

                        <td className="px-4 py-2.5">
                          <div className="flex items-center gap-2">
                            <RoleDropdown
                              value={u.role}
                              disabled={saving === u.id}
                              ariaLabel={`Cambiar rol de ${name}`}
                              onChange={role => changeRole(u.id, role)}
                            />
                            {saving === u.id && (
                              <span className="text-xs text-[var(--color-ink-sub)]">Guardando…</span>
                            )}
                          </div>
                        </td>

                        <td className="px-4 py-2.5 text-right">
                          <button
                            type="button"
                            disabled={isSelf}
                            onClick={() => requestDelete([u])}
                            aria-label={`Eliminar a ${name}`}
                            title={isSelf ? 'No puedes eliminarte a ti mismo' : `Eliminar a ${name}`}
                            className="w-8 h-8 inline-flex items-center justify-center rounded-lg border border-transparent text-[var(--color-ink-muted)] hover:text-red-600 hover:bg-red-50 hover:border-red-200 focus-visible:outline-2 focus-visible:outline-red-600 disabled:opacity-30 disabled:pointer-events-none transition-colors"
                          >
                            <Trash2 size={15} />
                          </button>
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>

            {/* Vista móvil (tarjetas) */}
            <div className="md:hidden divide-y divide-[var(--color-border)]">
              {users.map(u => {
                const name = displayName(u)
                const isSelf = u.id === currentUid
                const isSelected = selectedIds.has(u.id)

                return (
                  <div key={u.id} className={`p-4 space-y-3 ${isSelected ? 'bg-red-50/40' : ''}`}>
                    <div className="flex items-start justify-between gap-2">
                      <div className="flex items-center gap-3 min-w-0">
                        <input
                          type="checkbox"
                          disabled={isSelf}
                          checked={isSelected}
                          onChange={() => toggleSelect(u.id)}
                          aria-label={`Seleccionar a ${name}`}
                          className="w-4 h-4 rounded border-[var(--color-border)] accent-[var(--color-brand-700)] shrink-0"
                        />
                        <div className="w-9 h-9 rounded-full bg-[var(--color-brand-100)] text-[var(--color-brand-700)] flex items-center justify-center text-xs font-bold shrink-0">
                          {name[0].toUpperCase()}
                        </div>
                        <div className="min-w-0">
                          <p className="font-semibold text-[var(--color-ink)] truncate">{name}</p>
                          <p className="text-xs text-[var(--color-ink-muted)]">{displayPhone(u)}</p>
                        </div>
                      </div>
                      <StatusBadge status={u.role} />
                    </div>

                    <button
                      type="button"
                      onClick={() => copyId(u.id)}
                      className="flex items-center gap-1.5 font-mono text-[11px] text-[var(--color-ink-sub)] break-all text-left"
                    >
                      <span>{u.id}</span>
                      {copiedId === u.id ? <Check size={12} className="text-emerald-600 shrink-0" /> : <Copy size={11} className="shrink-0" />}
                    </button>

                    <div className="flex items-center justify-between gap-2 pt-1">
                      <RoleDropdown
                        value={u.role}
                        disabled={saving === u.id}
                        ariaLabel={`Cambiar rol de ${name}`}
                        onChange={role => changeRole(u.id, role)}
                      />
                      <button
                        type="button"
                        disabled={isSelf}
                        onClick={() => requestDelete([u])}
                        aria-label={`Eliminar a ${name}`}
                        className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium text-red-600 border border-red-200 hover:bg-red-50 disabled:opacity-30"
                      >
                        <Trash2 size={13} /> Eliminar
                      </button>
                    </div>
                  </div>
                )
              })}
            </div>

            {/* Paginación */}
            {pages > 1 && (
              <div className="flex items-center justify-between px-4 py-3 border-t border-[var(--color-border)] bg-[var(--color-surface-subtle)]">
                <p className="text-xs text-[var(--color-ink-muted)]">
                  {page * PAGE + 1}–{Math.min((page + 1) * PAGE, total)} de {total}
                </p>
                <div className="flex gap-1.5">
                  <button
                    disabled={page === 0}
                    onClick={() => setPage(p => p - 1)}
                    className="btn-ghost py-1 px-2.5 text-xs disabled:opacity-40"
                  >
                    ← Anterior
                  </button>
                  <button
                    disabled={page >= pages - 1}
                    onClick={() => setPage(p => p + 1)}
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

      {deleteTargets && (
        <ConfirmModal
          title={
            deleteTargets.length === 1
              ? `¿Eliminar a ${displayName(deleteTargets[0])}?`
              : `¿Eliminar ${deleteTargets.length} usuarios?`
          }
          description={
            deleteTargets.length === 1
              ? `Se eliminará permanentemente la cuenta de ${displayName(deleteTargets[0])} y su registro quedará en Auditoría. Esta acción no se puede deshacer.`
              : `Se eliminarán permanentemente ${deleteTargets.length} cuentas seleccionadas y cada eliminación quedará registrada en Auditoría. Esta acción no se puede deshacer.`
          }
          confirmLabel={deleteTargets.length === 1 ? 'Eliminar usuario' : `Eliminar (${deleteTargets.length})`}
          danger
          loading={deleting}
          onConfirm={handleConfirmDelete}
          onCancel={() => !deleting && setDeleteTargets(null)}
        />
      )}
    </div>
  )
}
