import { useEffect, useState } from 'react'
import {
  Bike, Pencil, Power, PowerOff, Search, UserPlus, X,
  Wifi, WifiOff, Car, ShieldCheck
} from 'lucide-react'
import { supabase } from '../../lib/supabase'
import type { Profile } from '../../lib/types'
import { EmptyState, Input, Skeleton } from '../../components/ui'
import CreateCourierModal from '../../components/admin/CreateCourierModal'
import DriverVerificationDrawer, { VERIF_BADGE, type DriverVerifProfile } from '../../components/admin/DriverVerificationDrawer'
import { useToast } from '../../components/common/ToastContext'

type FilterMode = 'todos' | 'pendiente' | 'en_revision' | 'correccion' | 'activo' | 'rechazado' | 'suspendido'

const VEHICLE_LABEL: Record<string, string> = {
  moto: 'Moto',
  bici: 'Bicicleta',
  carro: 'Carro',
}
const VEHICLE_ICON: Record<string, React.ReactNode> = {
  moto:  <Bike  size={12} />,
  bici:  <Bike  size={12} />,
  carro: <Car   size={12} />,
}

function initials(name?: string | null) {
  return (name ?? '?').split(' ').slice(0, 2).map(w => w[0]).join('').toUpperCase()
}

export default function RepartidoresPage() {
  const [repartidores, setRepartidores] = useState<Profile[]>([])
  const [loading,     setLoading]     = useState(true)
  const [loadError,   setLoadError]   = useState<string | null>(null)
  const [showModal,   setShowModal]   = useState(false)
  const [toggling,    setToggling]    = useState<string | null>(null)
  const [filter,      setFilter]      = useState<FilterMode>('todos')
  const [search,      setSearch]      = useState('')
  const [editing,     setEditing]     = useState<Profile | null>(null)
  const [editName,    setEditName]    = useState('')
  const [editPhone,   setEditPhone]   = useState('')
  const [editVehicle, setEditVehicle] = useState<'moto' | 'bici' | 'carro'>('moto')
  const [editPlate,   setEditPlate]   = useState('')
  const [savingEdit,  setSavingEdit]  = useState(false)
  const [verifying,   setVerifying]   = useState<DriverVerifProfile | null>(null)
  const [docCounts,   setDocCounts]   = useState<Record<string, number>>({})
  const [unreadCounts, setUnreadCounts] = useState<Record<string, number>>({})
  const toast = useToast()

  async function loadRepartidores() {
    setLoading(true)
    setLoadError(null)
    try {
      const [{ data, error }, { data: docsData }, { data: unreadData }] = await Promise.all([
        supabase.from('profiles').select('*').eq('role', 'repartidor').order('full_name'),
        supabase.from('documentos_repartidor').select('repartidor_id, estado'),
        supabase.from('mensajes_verificacion').select('repartidor_id').eq('autor', 'repartidor').eq('leido', false),
      ])
      if (error) throw error
      setRepartidores((data as Profile[]) ?? [])
      const approvedMap: Record<string, number> = {}
      for (const d of (docsData as { repartidor_id: string; estado: string }[] | null) ?? []) {
        if (d.estado === 'aprobado') approvedMap[d.repartidor_id] = (approvedMap[d.repartidor_id] || 0) + 1
      }
      setDocCounts(approvedMap)
      const unreadMap: Record<string, number> = {}
      for (const m of (unreadData as { repartidor_id: string }[] | null) ?? []) {
        unreadMap[m.repartidor_id] = (unreadMap[m.repartidor_id] || 0) + 1
      }
      setUnreadCounts(unreadMap)
    } catch {
      setLoadError('No se pudo cargar la lista. Verifica tu conexión.')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { loadRepartidores() }, [])

  async function toggleActive(id: string, currentActive: boolean) {
    setToggling(id)
    try {
      const { error } = await supabase
        .from('profiles')
        .update({ is_active: !currentActive })
        .eq('id', id)
      if (error) throw error
      setRepartidores(prev =>
        prev.map(r => (r.id === id ? { ...r, is_active: !currentActive } : r))
      )
      toast.success(currentActive ? 'Repartidor desactivado' : 'Repartidor activado')
    } catch {
      toast.error('Error al cambiar estado')
    } finally {
      setToggling(null)
    }
  }

  function openEdit(r: Profile) {
    setEditing(r)
    setEditName(r.full_name ?? '')
    setEditPhone(r.phone ?? '')
    setEditVehicle(r.vehicle_type === 'bici' || r.vehicle_type === 'carro' ? r.vehicle_type : 'moto')
    setEditPlate(r.plate ?? '')
  }

  async function saveEdit(e: React.FormEvent) {
    e.preventDefault()
    if (!editing || !editName.trim()) { toast.error('El nombre es obligatorio'); return }
    setSavingEdit(true)
    const patch = {
      full_name:    editName.trim(),
      phone:        editPhone.trim(),
      vehicle_type: editVehicle,
      plate:        editVehicle === 'bici' ? null : (editPlate.trim().toUpperCase() || null),
    }
    const { error } = await supabase.from('profiles').update(patch).eq('id', editing.id)
    setSavingEdit(false)
    if (error) { toast.error('No se pudo actualizar: ' + error.message); return }
    setRepartidores(prev => prev.map(r => (r.id === editing.id ? { ...r, ...patch } : r)))
    toast.success('Datos actualizados')
    setEditing(null)
  }

  const getVerifStatus = (r: Profile) => ((r as unknown as DriverVerifProfile).estado_verificacion || (r.is_active ? 'activo' : 'pendiente'))

  const counts = {
    todos:       repartidores.length,
    pendiente:   repartidores.filter(r => getVerifStatus(r) === 'pendiente').length,
    en_revision: repartidores.filter(r => getVerifStatus(r) === 'en_revision').length,
    correccion:  repartidores.filter(r => getVerifStatus(r) === 'correccion').length,
    activo:      repartidores.filter(r => getVerifStatus(r) === 'activo').length,
    rechazado:   repartidores.filter(r => getVerifStatus(r) === 'rechazado').length,
    suspendido:  repartidores.filter(r => getVerifStatus(r) === 'suspendido').length,
  }

  const filtered = repartidores.filter(r => {
    if (filter !== 'todos' && getVerifStatus(r) !== filter) return false
    const q = search.trim().toLowerCase()
    if (!q) return true
    return (
      (r.full_name ?? '').toLowerCase().includes(q) ||
      (r.phone ?? '').toLowerCase().includes(q) ||
      (r.plate ?? '').toLowerCase().includes(q)
    )
  })

  const FILTERS: [FilterMode, string, string][] = [
    ['todos',       'Todos',       String(counts.todos)],
    ['pendiente',   'Pendientes',  String(counts.pendiente)],
    ['en_revision', 'En revisión', String(counts.en_revision)],
    ['correccion',  'Corrección',  String(counts.correccion)],
    ['activo',      'Activos',     String(counts.activo)],
    ['rechazado',   'Rechazados',  String(counts.rechazado)],
    ['suspendido',  'Suspendidos', String(counts.suspendido)],
  ]

  return (
    <div className="animate-in space-y-5">
      {/* ── Header ─────────────────────────────────────────────────────────── */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-[var(--color-ink-sub)] mb-0.5">
            Panel Admin
          </p>
          <h1 className="font-display text-2xl font-bold text-[var(--color-ink)]">
            Repartidores
            {repartidores.length > 0 && (
              <span className="ml-2 text-base font-semibold text-[var(--color-ink-muted)]">
                ({repartidores.length})
              </span>
            )}
          </h1>
        </div>
        <div className="flex items-center gap-2">
          <div className="relative">
            <Search size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-[var(--color-ink-sub)] pointer-events-none" />
            <Input
              value={search}
              onChange={e => setSearch(e.target.value)}
              placeholder="Nombre, teléfono o placa…"
              aria-label="Buscar repartidores"
              className="pl-8 w-56"
            />
          </div>
          <button onClick={() => setShowModal(true)} className="btn-primary shrink-0">
            <UserPlus size={15} />
            Crear repartidor
          </button>
        </div>
      </div>

      {/* ── KPI chips ──────────────────────────────────────────────────────── */}
      <div className="flex flex-wrap gap-2">
        {FILTERS.map(([key, label, count]) => (
          <button
            key={key}
            onClick={() => setFilter(key)}
            className={`inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full text-xs font-semibold transition-all ${
              filter === key
                ? 'bg-[var(--color-brand-700)] text-white shadow-sm'
                : 'bg-[var(--color-surface)] text-[var(--color-ink-muted)] border border-[var(--color-border)] hover:border-[var(--color-brand-700)] hover:text-[var(--color-brand-700)]'
            }`}
          >
            {label}
            <span className={`px-1.5 py-0.5 rounded-full text-[10px] font-bold ${
              filter === key ? 'bg-white/20 text-white' : 'bg-[var(--color-bg)] text-[var(--color-ink-sub)]'
            }`}>{count}</span>
          </button>
        ))}
      </div>

      {/* ── Tabla / cards ──────────────────────────────────────────────────── */}
      <div className="card overflow-hidden">
        {loadError ? (
          <div className="p-10 text-center space-y-3">
            <p className="text-[var(--color-ink-muted)]">{loadError}</p>
            <button onClick={loadRepartidores} className="btn-primary mx-auto">Reintentar</button>
          </div>
        ) : loading ? (
          <div className="p-5 space-y-3">
            {Array(5).fill(0).map((_, i) => <Skeleton key={i} className="h-14 w-full rounded-xl" />)}
          </div>
        ) : filtered.length === 0 ? (
          <EmptyState
            icon={<Bike size={22} />}
            title="Sin repartidores"
            description={
              repartidores.length === 0
                ? 'Crea el primer repartidor con el botón de arriba.'
                : 'No hay repartidores con este filtro.'
            }
            action={
              <button onClick={() => setShowModal(true)} className="btn-primary">
                <UserPlus size={16} /> Crear repartidor
              </button>
            }
          />
        ) : (
          <>
            {/* Desktop table */}
            <div className="hidden md:block overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="border-b border-[var(--color-border)] bg-[var(--color-bg)]">
                    {['Repartidor', 'Contacto', 'Vehículo', 'Estado', 'Cuenta', 'Acciones'].map(h => (
                      <th key={h} className="text-left px-5 py-3.5 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide whitespace-nowrap">
                        {h}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody className="divide-y divide-[var(--color-border)]">
                  {filtered.map(r => (
                    <tr key={r.id} className="hover:bg-[var(--color-bg)] transition-colors group">
                      {/* Avatar + nombre */}
                      <td className="px-5 py-3.5">
                        <div className="flex items-center gap-3">
                          <div className="relative shrink-0">
                            <div className="w-9 h-9 rounded-full bg-gradient-to-br from-[var(--color-brand-100)] to-[var(--color-brand-200)] text-[var(--color-brand-700)] flex items-center justify-center text-xs font-bold">
                              {initials(r.full_name)}
                            </div>
                            <span className={`absolute -bottom-0.5 -right-0.5 w-3 h-3 rounded-full border-2 border-white ${
                              r.is_available ? 'bg-emerald-500' : 'bg-slate-300'
                            }`} />
                          </div>
                          <span className="font-semibold text-[var(--color-ink)]">{r.full_name || '—'}</span>
                        </div>
                      </td>
                      {/* Teléfono */}
                      <td className="px-5 py-3.5 text-[var(--color-ink-muted)] text-xs">{r.phone || '—'}</td>
                      {/* Vehículo */}
                      <td className="px-5 py-3.5">
                        <div className="flex items-center gap-1.5 flex-wrap">
                          <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-[var(--color-bg)] border border-[var(--color-border)] text-xs font-medium text-[var(--color-ink)]">
                            {VEHICLE_ICON[r.vehicle_type ?? 'moto']}
                            {r.vehicle_type ? (VEHICLE_LABEL[r.vehicle_type] ?? r.vehicle_type) : 'Sin definir'}
                          </span>
                          {r.plate && (
                            <span className="px-2 py-0.5 rounded bg-slate-100 text-slate-700 font-mono text-xs font-semibold tracking-wider">
                              {r.plate}
                            </span>
                          )}
                        </div>
                      </td>
                      {/* Disponibilidad */}
                      <td className="px-5 py-3.5">
                        <span className={`inline-flex items-center gap-1.5 text-xs font-semibold ${
                          r.is_available ? 'text-emerald-700' : 'text-[var(--color-ink-sub)]'
                        }`}>
                          {r.is_available
                            ? <Wifi size={13} className="text-emerald-500" />
                            : <WifiOff size={13} className="text-slate-400" />
                          }
                          {r.is_available ? 'En línea' : 'Desconectado'}
                        </span>
                      </td>
                      {/* Estado verificación + progreso docs + avisos sin leer */}
                      <td className="px-5 py-3.5">
                        {(() => {
                          const st = getVerifStatus(r)
                          const b = VERIF_BADGE[st] || VERIF_BADGE.pendiente
                          const approved = docCounts[r.id] || 0
                          const unread = unreadCounts[r.id] || 0
                          return (
                            <div className="space-y-1">
                              <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-bold border ${b.cls}`}>
                                {b.label}
                              </span>
                              <div className="text-[11px] text-[var(--color-ink-muted)]">
                                {approved} de 3 aprobados
                                {unread > 0 && (
                                  <span className="ml-1.5 px-1.5 py-0.5 rounded-full bg-orange-600 text-white font-bold text-[10px]">
                                    {unread} aviso{unread > 1 ? 's' : ''}
                                  </span>
                                )}
                              </div>
                            </div>
                          )
                        })()}
                      </td>
                      {/* Acciones */}
                      <td className="px-5 py-3.5">
                        <div className="flex items-center gap-2 opacity-90 group-hover:opacity-100 transition-opacity">
                          <button
                            onClick={() => setVerifying(r as unknown as DriverVerifProfile)}
                            className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-xs font-bold bg-[#00AF57] text-white hover:brightness-110 transition"
                          >
                            <ShieldCheck size={13} /> Verificar
                          </button>
                          <button
                            onClick={() => openEdit(r)}
                            className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-xs font-medium bg-[var(--color-bg)] text-[var(--color-ink)] hover:bg-[var(--color-border)] transition-colors border border-[var(--color-border)]"
                          >
                            <Pencil size={12} /> Editar
                          </button>
                          <button
                            onClick={() => toggleActive(r.id, r.is_active)}
                            disabled={toggling === r.id}
                            className={`inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-xs font-medium transition-colors disabled:opacity-50 ${
                              r.is_active
                                ? 'bg-red-50 text-red-700 hover:bg-red-100 border border-red-100'
                                : 'bg-emerald-50 text-emerald-700 hover:bg-emerald-100 border border-emerald-100'
                            }`}
                          >
                            {toggling === r.id
                              ? <span className="w-3 h-3 border-2 border-current border-t-transparent rounded-full animate-spin" />
                              : r.is_active ? <PowerOff size={13} /> : <Power size={13} />
                            }
                            {r.is_active ? 'Desactivar' : 'Activar'}
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Mobile cards */}
            <div className="md:hidden divide-y divide-[var(--color-border)]">
              {filtered.map(r => (
                <div key={r.id} className="p-4 flex items-start gap-3">
                  <div className="relative shrink-0">
                    <div className="w-11 h-11 rounded-full bg-gradient-to-br from-[var(--color-brand-100)] to-[var(--color-brand-200)] text-[var(--color-brand-700)] flex items-center justify-center text-sm font-bold">
                      {initials(r.full_name)}
                    </div>
                    <span className={`absolute -bottom-0.5 -right-0.5 w-3.5 h-3.5 rounded-full border-2 border-white ${
                      r.is_available ? 'bg-emerald-500' : 'bg-slate-300'
                    }`} />
                  </div>
                  <div className="flex-1 min-w-0">
                    <p className="font-semibold text-[var(--color-ink)] truncate">{r.full_name || '—'}</p>
                    <p className="text-xs text-[var(--color-ink-muted)]">{r.phone || '—'}</p>
                    <div className="flex items-center gap-2 mt-2 flex-wrap">
                      {r.vehicle_type && (
                        <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-[var(--color-bg)] border border-[var(--color-border)] text-xs">
                          {VEHICLE_ICON[r.vehicle_type]}
                          {VEHICLE_LABEL[r.vehicle_type]}
                        </span>
                      )}
                      {r.plate && (
                        <span className="font-mono text-xs font-semibold text-slate-600">{r.plate}</span>
                      )}
                      {(() => {
                        const st = getVerifStatus(r)
                        const b = VERIF_BADGE[st] || VERIF_BADGE.pendiente
                        return (
                          <span className={`px-2 py-0.5 rounded-full text-[11px] font-bold border ${b.cls}`}>
                            {b.label} · {docCounts[r.id] || 0}/3
                          </span>
                        )
                      })()}
                    </div>
                  </div>
                  <div className="flex flex-col gap-1.5 shrink-0">
                    <button
                      onClick={() => setVerifying(r as unknown as DriverVerifProfile)}
                      className="p-2 rounded-lg bg-[#00AF57] text-white"
                      aria-label="Verificar documentos"
                    >
                      <ShieldCheck size={14} />
                    </button>
                    <button type="button" onClick={() => openEdit(r)} aria-label="Editar repartidor" title="Editar repartidor" className="p-2 rounded-lg bg-[var(--color-bg)] border border-[var(--color-border)]">
                      <Pencil size={14} className="text-[var(--color-ink-muted)]" />
                    </button>
                    <button
                      type="button"
                      onClick={() => toggleActive(r.id, r.is_active)}
                      disabled={toggling === r.id}
                      aria-label={r.is_active ? 'Desactivar repartidor' : 'Activar repartidor'}
                      title={r.is_active ? 'Desactivar repartidor' : 'Activar repartidor'}
                      className={`p-2 rounded-lg border ${r.is_active ? 'bg-red-50 border-red-100 text-red-600' : 'bg-emerald-50 border-emerald-100 text-emerald-600'}`}
                    >
                      {r.is_active ? <PowerOff size={14} /> : <Power size={14} />}
                    </button>
                  </div>
                </div>
              ))}
            </div>
          </>
        )}
      </div>

      {/* ── Drawer verificación + mensajería ───────────────────────────────── */}
      {verifying && (
        <DriverVerificationDrawer
          driver={verifying}
          onClose={() => setVerifying(null)}
          onUpdated={loadRepartidores}
        />
      )}

      {/* ── Modal crear ─────────────────────────────────────────────────────── */}
      {showModal && (
        <CreateCourierModal
          onClose={() => setShowModal(false)}
          onSuccess={() => {
            loadRepartidores()
            toast.success('Repartidor creado exitosamente')
          }}
        />
      )}

      {/* ── Modal editar ────────────────────────────────────────────────────── */}
      {editing && (
        <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-[var(--color-surface)] border border-[var(--color-border)] rounded-[var(--radius-lg)] shadow-2xl w-full max-w-md overflow-hidden animate-in">
            <div className="px-5 py-4 border-b border-[var(--color-border)] flex items-center justify-between bg-[var(--color-bg)]">
              <div className="flex items-center gap-2.5">
                <div className="w-8 h-8 rounded-lg bg-[var(--color-brand-100)] flex items-center justify-center">
                  <Pencil size={14} className="text-[var(--color-brand-700)]" />
                </div>
                <h2 className="font-display font-bold text-base text-[var(--color-ink)]">
                  Editar repartidor
                </h2>
              </div>
              <button onClick={() => setEditing(null)} className="btn-ghost p-1.5 rounded-lg" aria-label="Cerrar">
                <X size={18} />
              </button>
            </div>
            <form onSubmit={saveEdit} className="p-5 space-y-4">
              <div>
                <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                  Nombre completo *
                </label>
                <Input value={editName} onChange={e => setEditName(e.target.value)} required />
              </div>
              <div>
                <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                  Teléfono
                </label>
                <Input value={editPhone} onChange={e => setEditPhone(e.target.value)} placeholder="0991234567" />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                    Vehículo
                  </label>
                  <select
                    value={editVehicle}
                    onChange={e => setEditVehicle(e.target.value as 'moto' | 'bici' | 'carro')}
                    className="w-full h-10 rounded-[var(--radius-md)] border border-[var(--color-border)] bg-[var(--color-surface)] px-3 text-sm text-[var(--color-ink)] focus:outline-none focus:ring-2 focus:ring-[var(--color-brand-700)]/30"
                  >
                    <option value="moto">Moto</option>
                    <option value="bici">Bicicleta</option>
                    <option value="carro">Carro</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide mb-1.5">
                    Placa
                  </label>
                  <Input
                    value={editPlate}
                    onChange={e => setEditPlate(e.target.value)}
                    disabled={editVehicle === 'bici'}
                    placeholder={editVehicle === 'bici' ? 'N/A' : 'ABC-1234'}
                  />
                </div>
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setEditing(null)} className="btn-ghost">
                  Cancelar
                </button>
                <button type="submit" disabled={savingEdit} className="btn-primary">
                  {savingEdit
                    ? <><span className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" /> Guardando…</>
                    : 'Guardar cambios'
                  }
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
