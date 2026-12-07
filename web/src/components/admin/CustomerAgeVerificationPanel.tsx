import { useEffect, useState, useCallback } from 'react'
import { CheckCircle2, XCircle, Eye, RefreshCw, ShieldCheck, X } from 'lucide-react'
import { supabase } from '../../lib/supabase'

interface CustomerAgeRow {
  id: string
  full_name: string | null
  email: string | null
  phone: string | null
  cedula: string | null
  birth_date: string | null
  es_mayor_de_edad: boolean
  age_verification_status: 'sin_enviar' | 'pendiente' | 'aprobado' | 'rechazado'
  age_verification_photo_path: string | null
  age_verification_reason: string | null
  age_consent_accepted_at: string | null
}

function calcAge(birthDate: string | null): number | null {
  if (!birthDate) return null
  const d = new Date(`${birthDate.slice(0, 10)}T00:00:00`)
  if (Number.isNaN(d.getTime())) return null
  const today = new Date()
  let age = today.getFullYear() - d.getFullYear()
  const m = today.getMonth() - d.getMonth()
  if (m < 0 || (m === 0 && today.getDate() < d.getDate())) age--
  return age
}

const STATUS_BADGE: Record<string, { label: string; cls: string }> = {
  pendiente:  { label: 'Pendiente',  cls: 'bg-amber-100 text-amber-800 border-amber-200' },
  aprobado:   { label: 'Aprobado',   cls: 'bg-emerald-100 text-emerald-800 border-emerald-200' },
  rechazado:  { label: 'Rechazado',  cls: 'bg-red-100 text-red-800 border-red-200' },
  sin_enviar: { label: 'Sin enviar', cls: 'bg-gray-100 text-gray-600 border-gray-200' },
}

export default function CustomerAgeVerificationPanel() {
  const [rows, setRows] = useState<CustomerAgeRow[]>([])
  const [loading, setLoading] = useState(true)
  const [filter, setFilter] = useState<'all' | 'pendiente' | 'aprobado' | 'rechazado'>('pendiente')
  const [selected, setSelected] = useState<CustomerAgeRow | null>(null)
  const [signedUrl, setSignedUrl] = useState<string | null>(null)
  const [loadingPhoto, setLoadingPhoto] = useState(false)
  const [reason, setReason] = useState('')
  const [saving, setSaving] = useState(false)
  const [feedback, setFeedback] = useState<string | null>(null)

  const loadRows = useCallback(async () => {
    setLoading(true)
    const { data, error } = await supabase
      .from('profiles')
      .select('id, full_name, email, phone, cedula, birth_date, es_mayor_de_edad, age_verification_status, age_verification_photo_path, age_verification_reason, age_consent_accepted_at')
      .eq('role', 'customer')
      .order('age_consent_accepted_at', { ascending: false, nullsFirst: false })
      .limit(200)
    if (!error && data) {
      setRows(data as CustomerAgeRow[])
    }
    setLoading(false)
  }, [])

  useEffect(() => { loadRows() }, [loadRows])

  async function openReview(row: CustomerAgeRow) {
    setSelected(row)
    setReason(row.age_verification_reason ?? '')
    setFeedback(null)
    setSignedUrl(null)
    if (row.age_verification_photo_path) {
      setLoadingPhoto(true)
      const { data } = await supabase.storage
        .from('customer-id-verifications')
        .createSignedUrl(row.age_verification_photo_path, 300)
      setSignedUrl(data?.signedUrl ?? null)
      setLoadingPhoto(false)
    }
  }

  async function submitDecision(approve: boolean) {
    if (!selected) return
    if (!approve && !reason.trim()) {
      setFeedback('Escribe el motivo del rechazo antes de continuar.')
      return
    }
    setSaving(true)
    setFeedback(null)
    const { error } = await supabase.rpc('admin_review_customer_age', {
      p_customer_id: selected.id,
      p_approve: approve,
      p_reason: approve ? null : reason.trim(),
    })
    setSaving(false)
    if (error) {
      setFeedback(error.message)
      return
    }
    setSelected(null)
    await loadRows()
  }

  const visible = rows.filter(r => {
    if (filter === 'all') return true
    return r.age_verification_status === filter
  })

  const pendingCount = rows.filter(r => r.age_verification_status === 'pendiente').length

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap gap-2">
          {([
            ['pendiente', `Pendientes (${pendingCount})`],
            ['aprobado', 'Aprobados'],
            ['rechazado', 'Rechazados'],
            ['all', 'Todos'],
          ] as const).map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => setFilter(key)}
              className={`px-3.5 py-1.5 rounded-xl text-xs font-bold transition-colors border ${
                filter === key
                  ? 'bg-[#0E5B33] text-white border-[#0E5B33]'
                  : 'bg-white text-[var(--color-ink-muted)] border-[var(--color-border)] hover:bg-[var(--color-bg)]'
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        <button
          type="button"
          onClick={loadRows}
          aria-label="Actualizar lista de verificaciones"
          className="btn-ghost text-xs"
        >
          <RefreshCw size={14} className={loading ? 'animate-spin' : ''} /> Actualizar
        </button>
      </div>

      <div className="card overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="bg-[var(--color-surface-subtle)] border-b border-[var(--color-border)] text-left text-xs uppercase tracking-wider text-[var(--color-ink-sub)]">
                <th className="px-4 py-3">Cliente</th>
                <th className="px-4 py-3">Cédula</th>
                <th className="px-4 py-3">Nacimiento / Edad</th>
                <th className="px-4 py-3">Estado</th>
                <th className="px-4 py-3 text-right">Acción</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--color-border)]">
              {loading ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-[var(--color-ink-muted)]">
                    Cargando verificaciones…
                  </td>
                </tr>
              ) : visible.length === 0 ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-[var(--color-ink-muted)]">
                    No hay clientes en este estado.
                  </td>
                </tr>
              ) : (
                visible.map(r => {
                  const age = calcAge(r.birth_date)
                  const st = STATUS_BADGE[r.age_verification_status] ?? STATUS_BADGE.sin_enviar
                  return (
                    <tr key={r.id} className="hover:bg-[var(--color-surface-subtle)]">
                      <td className="px-4 py-3">
                        <p className="font-semibold text-[var(--color-ink)]">{r.full_name || 'Sin nombre'}</p>
                        <p className="text-xs text-[var(--color-ink-muted)]">{r.email || r.phone || '—'}</p>
                      </td>
                      <td className="px-4 py-3 font-mono text-xs text-[var(--color-ink)]">{r.cedula || '—'}</td>
                      <td className="px-4 py-3 text-xs text-[var(--color-ink)]">
                        {r.birth_date ? `${r.birth_date.slice(0, 10)}${age !== null ? ` (${age} años)` : ''}` : '—'}
                      </td>
                      <td className="px-4 py-3">
                        <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-bold border ${st.cls}`}>
                          {st.label}
                        </span>
                        {r.age_verification_reason && (
                          <p className="text-[11px] text-red-700 mt-1 max-w-[220px] truncate" title={r.age_verification_reason}>
                            {r.age_verification_reason}
                          </p>
                        )}
                      </td>
                      <td className="px-4 py-3 text-right">
                        <button
                          type="button"
                          onClick={() => openReview(r)}
                          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-[#0E5B33] hover:bg-[#0a3d24] text-white text-xs font-bold"
                        >
                          <Eye size={13} /> Revisar
                        </button>
                      </td>
                    </tr>
                  )
                })
              )}
            </tbody>
          </table>
        </div>
      </div>

      {selected && (
        <div role="dialog" aria-modal="true" aria-label="Revisión de edad (+18)" className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl shadow-2xl max-w-lg w-full overflow-hidden border border-[var(--color-border)]">
            <div className="px-5 py-4 bg-[#0E5B33] text-white flex items-center justify-between">
              <div className="flex items-center gap-2">
                <ShieldCheck size={18} className="text-[#FFD43B]" />
                <h2 className="font-display font-bold text-base">Revisión de edad (+18)</h2>
              </div>
              <button
                type="button"
                onClick={() => setSelected(null)}
                aria-label="Cerrar revisión"
                className="p-1 rounded-lg hover:bg-white/15 text-white"
              >
                <X size={18} />
              </button>
            </div>

            <div className="p-5 space-y-4 max-h-[80vh] overflow-y-auto">
              <div className="grid grid-cols-2 gap-3 text-xs bg-[var(--color-surface-subtle)] p-3 rounded-xl border border-[var(--color-border)]">
                <div>
                  <p className="text-[var(--color-ink-sub)]">Cliente</p>
                  <p className="font-bold text-[var(--color-ink)]">{selected.full_name || 'Sin nombre'}</p>
                </div>
                <div>
                  <p className="text-[var(--color-ink-sub)]">Cédula</p>
                  <p className="font-mono font-bold text-[var(--color-ink)]">{selected.cedula || 'No registrada'}</p>
                </div>
                <div>
                  <p className="text-[var(--color-ink-sub)]">Fecha de nacimiento</p>
                  <p className="font-bold text-[var(--color-ink)]">
                    {selected.birth_date ? `${selected.birth_date.slice(0, 10)} (${calcAge(selected.birth_date) ?? '?'} años)` : 'No registrada'}
                  </p>
                </div>
                <div>
                  <p className="text-[var(--color-ink-sub)]">Consentimiento de datos</p>
                  <p className="font-bold text-emerald-700">
                    {selected.age_consent_accepted_at ? 'Aceptado ✓' : 'Pendiente'}
                  </p>
                </div>
              </div>

              <div>
                <p className="text-xs font-bold text-[var(--color-ink)] mb-2">Foto privada de cédula</p>
                {loadingPhoto ? (
                  <div className="h-44 rounded-xl bg-[var(--color-bg)] flex items-center justify-center text-xs text-[var(--color-ink-muted)]">
                    Cargando imagen segura…
                  </div>
                ) : signedUrl ? (
                  <img
                    src={signedUrl}
                    alt="Foto de cédula del cliente"
                    className="w-full max-h-64 object-contain rounded-xl border border-[var(--color-border)] bg-black/5"
                  />
                ) : (
                  <div className="h-28 rounded-xl bg-[var(--color-bg)] border border-dashed border-[var(--color-border)] flex items-center justify-center text-xs text-[var(--color-ink-muted)]">
                    Este cliente aún no ha subido foto de su cédula.
                  </div>
                )}
              </div>

              <div>
                <label htmlFor="reject-reason" className="block text-xs font-bold text-[var(--color-ink)] mb-1">
                  Motivo de rechazo (obligatorio solo si rechazas)
                </label>
                <input
                  id="reject-reason"
                  type="text"
                  value={reason}
                  onChange={e => setReason(e.target.value)}
                  placeholder="Ej. Foto borrosa, cédula no coincide o menor de edad"
                  className="input"
                />
              </div>

              {feedback && (
                <p className="text-xs font-semibold text-red-700 bg-red-50 border border-red-200 rounded-lg px-3 py-2">
                  {feedback}
                </p>
              )}

              <div className="flex gap-3 pt-1">
                <button
                  type="button"
                  disabled={saving}
                  onClick={() => submitDecision(false)}
                  className="flex-1 inline-flex items-center justify-center gap-1.5 py-2.5 px-4 rounded-xl bg-red-600 hover:bg-red-700 text-white text-xs font-bold disabled:opacity-50"
                >
                  <XCircle size={15} /> Rechazar
                </button>
                <button
                  type="button"
                  disabled={saving}
                  onClick={() => submitDecision(true)}
                  className="flex-1 inline-flex items-center justify-center gap-1.5 py-2.5 px-4 rounded-xl bg-[#FFD43B] hover:brightness-95 text-[#0E5B33] text-xs font-extrabold disabled:opacity-50"
                >
                  <CheckCircle2 size={15} /> Aprobar (+18)
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
