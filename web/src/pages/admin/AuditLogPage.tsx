import { useEffect, useState } from 'react'
import { FileText } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import { EmptyState, Skeleton } from '../../components/ui'

interface AuditEntry {
  id: string
  user_id: string | null
  action: string
  table_name: string | null
  record_id: string | null
  created_at: string
  old_data: unknown
  new_data: unknown
}

const ACTION_LABEL: Record<string, string> = {
  create: 'Crear',
  update: 'Actualizar',
  delete: 'Eliminar',
  login: 'Login',
  logout: 'Logout',
  role_change: 'Cambio de rol',
  status_change: 'Cambio de estado',
  assign_courier: 'Asignar repartidor',
  create_courier: 'Crear repartidor',
  pin_verification: 'Validación de PIN',
  pin_locked: 'PIN bloqueado (3 intentos)',
  pin_unlocked: 'PIN desbloqueado',
}

const PAGE_SIZE = 20

export default function AuditLogPage() {
  const [logs, setLogs]         = useState<AuditEntry[]>([])
  const [total, setTotal]       = useState(0)
  const [loading, setLoading]   = useState(true)
  const [actionFilter, setActionFilter] = useState('')
  const [page, setPage]         = useState(0)
  const [expandedId, setExpandedId] = useState<string | null>(null)

  useEffect(() => {
    let cancelled = false
    async function load() {
      setLoading(true)
      let q = supabase
        .from('audit_log')
        .select('*', { count: 'exact' })
        .order('created_at', { ascending: false })
        .range(page * PAGE_SIZE, (page + 1) * PAGE_SIZE - 1)

      if (actionFilter) q = q.eq('action', actionFilter)

      const { data, count } = await q
      if (!cancelled) {
        setLogs((data as AuditEntry[]) ?? [])
        setTotal(count ?? 0)
        setLoading(false)
      }
    }
    load()
    return () => { cancelled = true }
  }, [page, actionFilter])

  const pages = Math.ceil(total / PAGE_SIZE)

  return (
    <div className="animate-in">
      <header className="mb-6 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-[var(--color-ink-sub)] mb-1">Admin</p>
          <h1 className="font-display text-2xl font-bold text-[var(--color-ink)]">
            Auditoría {total > 0 && `(${total})`}
          </h1>
        </div>
        <select
          value={actionFilter}
          onChange={e => { setActionFilter(e.target.value); setPage(0); setExpandedId(null) }}
          aria-label="Filtrar por acción"
          className="h-10 rounded-[var(--radius-md)] border border-[var(--color-border)] bg-[var(--color-surface)] px-3 text-sm text-[var(--color-ink)]"
        >
          <option value="">Todas las acciones</option>
          {Object.entries(ACTION_LABEL).map(([k, label]) => (
            <option key={k} value={k}>{label}</option>
          ))}
        </select>
      </header>

      <div className="card overflow-hidden">
        {loading ? (
          <div className="p-5 space-y-3">
            {Array(8).fill(0).map((_, i) => <Skeleton key={i} className="h-10 w-full" />)}
          </div>
        ) : logs.length === 0 ? (
          <EmptyState
            icon={<FileText size={20} />}
            title="Sin registros"
            description="No hay eventos de auditoría que coincidan."
          />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="border-b border-[var(--color-border)] bg-[var(--color-bg)]">
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide">Fecha</th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide">Acción</th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide">Tabla</th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide">Usuario</th>
                    <th className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide">Detalles</th>
                  </tr>
                </thead>
                <tbody>
                  {logs.map(log => {
                    const isOpen = expandedId === log.id
                    return (
                      <tr
                        key={log.id}
                        className="border-b border-[var(--color-border)] last:border-0 hover:bg-[var(--color-bg)] transition-colors"
                      >
                        <td className="px-4 py-3 text-xs text-[var(--color-ink-muted)] whitespace-nowrap">
                          {new Date(log.created_at).toLocaleString('es', {
                            day: '2-digit',
                            month: 'short',
                            hour: '2-digit',
                            minute: '2-digit',
                          })}
                        </td>
                        <td className="px-4 py-3">
                          <span className="badge">
                            {ACTION_LABEL[log.action] || log.action}
                          </span>
                        </td>
                        <td className="px-4 py-3 text-[var(--color-ink-muted)] font-mono text-xs">
                          {log.table_name || '—'}
                        </td>
                        <td className="px-4 py-3 text-[var(--color-ink-muted)] font-mono text-xs">
                          {log.user_id?.slice(0, 8) || 'Sistema'}
                        </td>
                        <td className="px-4 py-3 text-xs">
                          {Boolean(log.new_data) && (
                            <div>
                              <button
                                type="button"
                                onClick={() => setExpandedId(isOpen ? null : log.id)}
                                className="text-[var(--color-brand-700)] font-medium hover:underline"
                              >
                                {isOpen ? 'Ocultar JSON' : 'Ver JSON'}
                              </button>
                              {isOpen && (
                                <pre className="mt-2 p-2 bg-[var(--color-bg)] rounded text-xs overflow-x-auto max-w-xs">
                                  {JSON.stringify(log.new_data, null, 2)}
                                </pre>
                              )}
                            </div>
                          )}
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>

            {pages > 1 && (
              <div className="flex items-center justify-between px-5 py-3 border-t border-[var(--color-border)]">
                <p className="text-xs text-[var(--color-ink-sub)]">
                  {page * PAGE_SIZE + 1}–{Math.min((page + 1) * PAGE_SIZE, total)} de {total}
                </p>
                <div className="flex gap-1">
                  <button
                    disabled={page === 0}
                    onClick={() => setPage(p => p - 1)}
                    className="btn-ghost py-1 px-3 text-xs disabled:opacity-40"
                  >
                    ← Anterior
                  </button>
                  <button
                    disabled={page >= pages - 1}
                    onClick={() => setPage(p => p + 1)}
                    className="btn-ghost py-1 px-3 text-xs disabled:opacity-40"
                  >
                    Siguiente →
                  </button>
                </div>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  )
}
