import { useCallback, useEffect, useRef, useState } from 'react'
import { Search, Users } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import type { Profile } from '../../lib/types'
import { StatusBadge, Skeleton, EmptyState, Input, SectionHeader } from '../ui'
import { useToast } from '../common/ToastContext'

const PAGE = 15
const DEBOUNCE_MS = 300

type RoleFilter = 'todos' | Profile['role']

const ROLE_FILTERS: { key: RoleFilter; label: string }[] = [
  { key: 'todos',      label: 'Todos' },
  { key: 'customer',   label: 'Clientes' },
  { key: 'restaurant', label: 'Negocios' },
  { key: 'repartidor', label: 'Repartidores' },
  { key: 'admin',      label: 'Admin' },
]

export default function UsersTable() {
  const [users,       setUsers]       = useState<Profile[]>([])
  const [total,       setTotal]       = useState(0)
  const [loading,     setLoading]     = useState(true)
  const [searchInput, setSearchInput] = useState('')
  const [search,      setSearch]      = useState('')
  const [roleFilter,  setRoleFilter]  = useState<RoleFilter>('todos')
  const [page,        setPage]        = useState(0)
  const [saving,      setSaving]      = useState<string | null>(null)
  const debounceRef = useRef<ReturnType<typeof setTimeout> | null>(null)
  const toast = useToast()

  // Paginación y búsqueda en el servidor para responder rápido con miles de usuarios
  const loadUsers = useCallback(async () => {
    setLoading(true)
    let q = supabase
      .from('profiles')
      .select('*', { count: 'exact' })
      .order('created_at', { ascending: false })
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
  }, [page, roleFilter, search, toast])

  useEffect(() => { loadUsers() }, [loadUsers])

  async function changeRole(id: string, role: Profile['role']) {
    const { data: { user } } = await supabase.auth.getUser()
    if (user?.id === id && role !== 'admin') {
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

  const pages = Math.ceil(total / PAGE)

  return (
    <div className="animate-in">
      <SectionHeader title={`Usuarios${total ? ` (${total})` : ''}`}>
        <div className="flex items-center gap-2">
          <div className="relative w-full sm:w-64">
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
              className="pl-8"
            />
          </div>
          <button
            onClick={loadUsers}
            className="btn-ghost px-3 py-2 text-xs"
            title="Recargar lista"
            aria-label="Recargar lista de usuarios"
          >
            ↺
          </button>
        </div>
      </SectionHeader>

      {/* Filtros por rol */}
      <div className="flex flex-wrap gap-2 mb-4">
        {ROLE_FILTERS.map(f => (
          <button
            key={f.key}
            onClick={() => { setRoleFilter(f.key); setPage(0) }}
            className={`px-3 py-1.5 rounded-[var(--radius-full)] text-xs font-semibold transition-colors ${
              roleFilter === f.key
                ? 'bg-[var(--color-brand-700)] text-white'
                : 'bg-[var(--color-surface)] text-[var(--color-ink-muted)] border border-[var(--color-border)] hover:text-[var(--color-ink)]'
            }`}
          >
            {f.label}
          </button>
        ))}
      </div>

      <div className="card overflow-hidden">
        {loading ? (
          <div className="p-5 space-y-3">
            {Array(5).fill(0).map((_, i) => <Skeleton key={i} className="h-10 w-full" />)}
          </div>
        ) : users.length === 0 ? (
          <EmptyState icon={<Users size={20}/>} title="Sin usuarios" description="No hay usuarios que coincidan con la búsqueda." />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="border-b border-[var(--color-border)] bg-[var(--color-bg)]">
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide">Usuario</th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide hidden md:table-cell">Teléfono / ID</th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide">Rol</th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide">Cambiar rol</th>
                  </tr>
                </thead>
                <tbody>
                  {users.map(u => (
                    <tr key={u.id} className="border-b border-[var(--color-border)] last:border-0 hover:bg-[var(--color-bg)] transition-colors">
                      <td className="px-4 py-3">
                        <div className="flex items-center gap-3">
                          <div className="w-9 h-9 rounded-full bg-[var(--color-brand-100)] text-[var(--color-brand-700)] flex items-center justify-center text-xs font-bold shrink-0">
                            {(u.full_name?.[0] ?? '?').toUpperCase()}
                          </div>
                          <div>
                            <span className="font-medium text-[var(--color-ink)] block">{u.full_name || '—'}</span>
                            {!u.is_active && <span className="text-[11px] font-semibold text-red-600">Desactivado</span>}
                          </div>
                        </div>
                      </td>
                      <td className="px-4 py-3 text-xs text-[var(--color-ink-muted)] hidden md:table-cell">
                        <span className="block">{u.phone || '—'}</span>
                        <span className="font-mono text-[11px] text-[var(--color-ink-sub)]">{u.id.slice(0, 8)}…</span>
                      </td>
                      <td className="px-4 py-3"><StatusBadge status={u.role} /></td>
                      <td className="px-4 py-3">
                        <select
                          value={u.role}
                          disabled={saving === u.id}
                          onChange={e => changeRole(u.id, e.target.value as Profile['role'])}
                          aria-label={`Cambiar rol de ${u.full_name || 'usuario'}`}
                          className="text-xs border border-[var(--color-border)] rounded-[var(--radius-md)] px-3 py-2 bg-[var(--color-surface)] text-[var(--color-ink)] focus-visible:outline-2 focus-visible:outline-[var(--color-brand-700)] disabled:opacity-50 cursor-pointer"
                        >
                          <option value="customer">cliente</option>
                          <option value="restaurant">restaurante</option>
                          <option value="admin">admin</option>
                          <option value="repartidor">repartidor</option>
                        </select>
                        {saving === u.id && <span className="ml-2 text-xs text-[var(--color-ink-sub)]">Guardando…</span>}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Paginación */}
            {pages > 1 && (
              <div className="flex items-center justify-between px-5 py-3 border-t border-[var(--color-border)]">
                <p className="text-xs text-[var(--color-ink-sub)]">
                  {page * PAGE + 1}–{Math.min((page + 1) * PAGE, total)} de {total}
                </p>
                <div className="flex gap-1">
                  <button disabled={page === 0} onClick={() => setPage(p => p - 1)} className="btn-ghost py-1 px-2.5 text-xs disabled:opacity-40">← Anterior</button>
                  <button disabled={page >= pages - 1} onClick={() => setPage(p => p + 1)} className="btn-ghost py-1 px-2.5 text-xs disabled:opacity-40">Siguiente →</button>
                </div>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  )
}
