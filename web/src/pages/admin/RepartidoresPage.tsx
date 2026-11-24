import { useEffect, useState } from 'react'
import { Bike, Pencil, Power, PowerOff, Search, UserPlus, X } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import type { Profile } from '../../lib/types'
import { EmptyState, Input, Skeleton, StatusBadge } from '../../components/ui'
import CreateCourierModal from '../../components/admin/CreateCourierModal'
import { useToast } from '../../components/common/ToastContext'

type FilterMode = 'todos' | 'activos' | 'en_linea' | 'inactivos'

const VEHICLE_LABEL: Record<string, string> = {
  moto: 'Moto',
  bici: 'Bicicleta',
  carro: 'Carro',
}

export default function RepartidoresPage() {
  const [repartidores, setRepartidores] = useState<Profile[]>([])
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [showModal, setShowModal] = useState(false)
  const [toggling, setToggling] = useState<string | null>(null)
  const [filter, setFilter] = useState<FilterMode>('todos')
  const [search, setSearch] = useState('')
  const [editing, setEditing] = useState<Profile | null>(null)
  const [editName, setEditName] = useState('')
  const [editPhone, setEditPhone] = useState('')
  const [editVehicle, setEditVehicle] = useState<'moto' | 'bici' | 'carro'>('moto')
  const [editPlate, setEditPlate] = useState('')
  const [savingEdit, setSavingEdit] = useState(false)
  const toast = useToast()

  async function loadRepartidores() {
    setLoading(true)
    setLoadError(null)
    try {
      const { data, error } = await supabase
        .from('profiles')
        .select('*')
        .eq('role', 'repartidor')
        .order('full_name')
      if (error) throw error
      setRepartidores((data as Profile[]) ?? [])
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
    if (!editing || !editName.trim()) {
      toast.error('El nombre es obligatorio')
      return
    }
    setSavingEdit(true)
    const patch = {
      full_name: editName.trim(),
      phone: editPhone.trim(),
      vehicle_type: editVehicle,
      plate: editVehicle === 'bici' ? null : (editPlate.trim().toUpperCase() || null),
    }
    const { error } = await supabase.from('profiles').update(patch).eq('id', editing.id)
    setSavingEdit(false)
    if (error) {
      toast.error('No se pudo actualizar: ' + error.message)
      return
    }
    setRepartidores(prev => prev.map(r => (r.id === editing.id ? { ...r, ...patch } : r)))
    toast.success('Datos del repartidor actualizados')
    setEditing(null)
  }

  const counts = {
    todos: repartidores.length,
    activos: repartidores.filter(r => r.is_active).length,
    en_linea: repartidores.filter(r => r.is_active && r.is_available).length,
    inactivos: repartidores.filter(r => !r.is_active).length,
  }

  const filtered = repartidores.filter(r => {
    if (filter === 'activos' && !r.is_active) return false
    if (filter === 'en_linea' && (!r.is_active || !r.is_available)) return false
    if (filter === 'inactivos' && r.is_active) return false
    const q = search.trim().toLowerCase()
    if (!q) return true
    return (
      (r.full_name ?? '').toLowerCase().includes(q) ||
      (r.phone ?? '').toLowerCase().includes(q) ||
      (r.plate ?? '').toLowerCase().includes(q)
    )
  })

  return (
    <div className="animate-in">
      <header className="mb-5 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-[var(--color-ink-sub)] mb-1">Admin</p>
          <h1 className="font-display text-2xl font-bold text-[var(--color-ink)]">
            Repartidores {repartidores.length > 0 && `(${repartidores.length})`}
          </h1>
        </div>
        <div className="flex items-center gap-3">
          <div className="relative w-full sm:w-56">
            <Search size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-[var(--color-ink-sub)]" />
            <Input
              value={search}
              onChange={e => setSearch(e.target.value)}
              placeholder="Nombre, teléfono o placa…"
              aria-label="Buscar repartidores"
              className="pl-8"
            />
          </div>
          <button onClick={() => setShowModal(true)} className="btn-primary shrink-0">
            <UserPlus size={16} />
            Crear repartidor
          </button>
        </div>
      </header>

      {/* Filtros rápidos */}
      <div className="flex flex-wrap gap-2 mb-4">
        {([
          ['todos', `Todos (${counts.todos})`],
          ['activos', `Activos (${counts.activos})`],
          ['en_linea', `En línea (${counts.en_linea})`],
          ['inactivos', `Inactivos (${counts.inactivos})`],
        ] as [FilterMode, string][]).map(([key, label]) => (
          <button
            key={key}
            onClick={() => setFilter(key)}
            className={`px-3 py-1.5 rounded-[var(--radius-full)] text-xs font-semibold transition-colors ${
              filter === key
                ? 'bg-[var(--color-brand-700)] text-white'
                : 'bg-[var(--color-surface)] text-[var(--color-ink-muted)] border border-[var(--color-border)] hover:text-[var(--color-ink)]'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      <div className="card overflow-hidden">
        {loadError ? (
          <div className="p-8 text-center space-y-3">
            <p className="text-[var(--color-ink-muted)]">{loadError}</p>
            <button onClick={loadRepartidores} className="btn-primary mx-auto">
              Reintentar
            </button>
          </div>
        ) : loading ? (
          <div className="p-5 space-y-3">
            {Array(4).fill(0).map((_, i) => <Skeleton key={i} className="h-12 w-full" />)}
          </div>
        ) : filtered.length === 0 ? (
          <EmptyState
            icon={<Bike size={20} />}
            title="Sin repartidores"
            description={repartidores.length === 0 ? 'Crea el primer repartidor usando el botón de arriba.' : 'No hay repartidores con este filtro.'}
            action={
              <button onClick={() => setShowModal(true)} className="btn-primary">
                <UserPlus size={16} />
                Crear repartidor
              </button>
            }
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-[var(--color-border)] bg-[var(--color-bg)]">
                  {['Nombre', 'Teléfono', 'Vehículo / Placa', 'Disponibilidad', 'Cuenta', 'Acciones'].map(h => (
                    <th key={h} className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide">
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {filtered.map(r => (
                  <tr
                    key={r.id}
                    className="border-b border-[var(--color-border)] last:border-0 hover:bg-[var(--color-bg)] transition-colors"
                  >
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-3">
                        <div className="w-9 h-9 rounded-full bg-[var(--color-brand-100)] text-[var(--color-brand-700)] flex items-center justify-center text-xs font-bold shrink-0">
                          {(r.full_name?.[0] ?? '?').toUpperCase()}
                        </div>
                        <span className="font-medium text-[var(--color-ink)]">{r.full_name || '—'}</span>
                      </div>
                    </td>
                    <td className="px-4 py-3 text-[var(--color-ink-muted)]">{r.phone || '—'}</td>
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-1.5 flex-wrap">
                        <span className="px-2 py-0.5 rounded-[var(--radius-full)] bg-[var(--color-bg)] border border-[var(--color-border)] text-xs font-medium text-[var(--color-ink)]">
                          {r.vehicle_type ? (VEHICLE_LABEL[r.vehicle_type] ?? r.vehicle_type) : 'Sin definir'}
                        </span>
                        {r.plate && (
                          <span className="px-2 py-0.5 rounded bg-slate-100 text-slate-700 font-mono text-xs font-semibold">
                            {r.plate}
                          </span>
                        )}
                      </div>
                    </td>
                    <td className="px-4 py-3">
                      <span className={`inline-flex items-center gap-1.5 text-xs font-semibold ${
                        r.is_available ? 'text-emerald-700' : 'text-[var(--color-ink-sub)]'
                      }`}>
                        <span className={`w-2 h-2 rounded-full ${r.is_available ? 'bg-emerald-500' : 'bg-slate-300'}`} />
                        {r.is_available ? 'En línea' : 'Desconectado'}
                      </span>
                    </td>
                    <td className="px-4 py-3">
                      <StatusBadge status={r.is_active ? 'open' : 'closed'} />
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-2">
                        <button
                          onClick={() => openEdit(r)}
                          className="flex items-center gap-1 px-2.5 py-1.5 rounded-[var(--radius-md)] text-xs font-medium bg-[var(--color-bg)] text-[var(--color-ink)] hover:bg-[var(--color-border)]/50 transition-colors"
                        >
                          <Pencil size={13} />
                          Editar
                        </button>
                        <button
                          onClick={() => toggleActive(r.id, r.is_active)}
                          disabled={toggling === r.id}
                          className={`flex items-center gap-1.5 px-2.5 py-1.5 rounded-[var(--radius-md)] text-xs font-medium transition-colors ${
                            r.is_active
                              ? 'bg-red-50 text-red-700 hover:bg-red-100'
                              : 'bg-green-50 text-green-700 hover:bg-green-100'
                          } disabled:opacity-50`}
                        >
                          {toggling === r.id ? (
                            <span className="w-3 h-3 border-2 border-current border-t-transparent rounded-full animate-spin" />
                          ) : r.is_active ? (
                            <PowerOff size={14} />
                          ) : (
                            <Power size={14} />
                          )}
                          {r.is_active ? 'Desactivar' : 'Activar'}
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {showModal && (
        <CreateCourierModal
          onClose={() => setShowModal(false)}
          onSuccess={() => {
            loadRepartidores()
            toast.success('Repartidor creado exitosamente')
          }}
        />
      )}

      {editing && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <div className="bg-[var(--color-surface)] border border-[var(--color-border)] rounded-[var(--radius-lg)] shadow-xl w-full max-w-md overflow-hidden animate-in">
            <div className="px-5 py-4 border-b border-[var(--color-border)] flex items-center justify-between">
              <h2 className="font-display font-bold text-base text-[var(--color-ink)]">
                Editar repartidor
              </h2>
              <button onClick={() => setEditing(null)} className="btn-ghost p-1" aria-label="Cerrar">
                <X size={18} />
              </button>
            </div>
            <form onSubmit={saveEdit} className="p-5 space-y-4">
              <div>
                <label className="block text-xs font-semibold text-[var(--color-ink-sub)] mb-1">Nombre completo *</label>
                <Input value={editName} onChange={e => setEditName(e.target.value)} required />
              </div>
              <div>
                <label className="block text-xs font-semibold text-[var(--color-ink-sub)] mb-1">Teléfono</label>
                <Input value={editPhone} onChange={e => setEditPhone(e.target.value)} placeholder="0991234567" />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-[var(--color-ink-sub)] mb-1">Vehículo</label>
                  <select
                    value={editVehicle}
                    onChange={e => setEditVehicle(e.target.value as 'moto' | 'bici' | 'carro')}
                    className="w-full h-10 rounded-[var(--radius-md)] border border-[var(--color-border)] bg-[var(--color-surface)] px-3 text-sm text-[var(--color-ink)]"
                  >
                    <option value="moto">Moto</option>
                    <option value="bici">Bicicleta</option>
                    <option value="carro">Carro</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-semibold text-[var(--color-ink-sub)] mb-1">Placa</label>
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
                  {savingEdit ? 'Guardando…' : 'Guardar cambios'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
