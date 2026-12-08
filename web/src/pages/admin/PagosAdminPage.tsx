import { useEffect, useState, useCallback } from 'react'
import { CheckCircle, XCircle, Eye, Clock, AlertCircle, ChevronLeft, ChevronRight } from 'lucide-react'
import { signedUrl } from '../../lib/storage'
import { supabase } from '../../lib/supabase'
import { useToast } from '../../components/common/ToastContext'
import { EmptyState, Skeleton, SectionHeader } from '../../components/ui'

interface PaymentProof {
  id:                string
  order_id:          string
  customer_id:       string
  image_url:         string
  reference_number:  string | null
  amount:            number
  status:            'pending' | 'verified' | 'rejected'
  rejection_reason:  string | null
  upload_date:       string
  verified_at:       string | null
  transfer_group_id?: string | null
  orders?:           { restaurant_name?: string | null } | null
  // join
  customer_name?:    string
  restaurant_name?:  string
}

interface ProofGroup {
  key: string
  primary: PaymentProof
  items: PaymentProof[]
  totalAmount: number
  restaurants: string[]
}

function groupPaymentProofs(list: PaymentProof[]): ProofGroup[] {
  const groups: ProofGroup[] = []
  for (const p of list) {
    const pTime = new Date(p.upload_date).getTime()
    const match = groups.find(g => {
      if (p.transfer_group_id && g.primary.transfer_group_id) {
        return p.transfer_group_id === g.primary.transfer_group_id
      }
      if (g.primary.customer_id === p.customer_id && g.primary.status === p.status) {
        const gTime = new Date(g.primary.upload_date).getTime()
        return Math.abs(gTime - pTime) <= 15_000
      }
      return false
    })
    const restName = p.orders?.restaurant_name || p.restaurant_name || `Pedido ${p.order_id.slice(0, 6)}`
    if (match) {
      match.items.push(p)
      match.totalAmount = Math.round((match.totalAmount + Number(p.amount || 0)) * 100) / 100
      if (!match.restaurants.includes(restName)) match.restaurants.push(restName)
    } else {
      groups.push({
        key: p.transfer_group_id ?? p.id,
        primary: p,
        items: [p],
        totalAmount: Math.round(Number(p.amount || 0) * 100) / 100,
        restaurants: [restName],
      })
    }
  }
  return groups
}

const PAGE_SIZE = 20

const STATUS_STYLES: Record<string, string> = {
  pending:  'bg-yellow-50 text-yellow-700 border-yellow-200',
  verified: 'bg-green-50  text-green-700  border-green-200',
  rejected: 'bg-red-50    text-red-700    border-red-200',
}
const STATUS_LABEL: Record<string, string> = {
  pending:  'Pendiente',
  verified: 'Verificado',
  rejected: 'Rechazado',
}

export default function PagosAdminPage() {
  const [proofs,        setProofs]        = useState<PaymentProof[]>([])
  const [total,         setTotal]         = useState(0)
  const [loading,       setLoading]       = useState(true)
  const [page,          setPage]          = useState(0)
  const [filterStatus,  setFilterStatus]  = useState<string>('pending')
  const [previewUrl,    setPreviewUrl]    = useState<string | null>(null)
  const [rejectGroup,   setRejectGroup]   = useState<ProofGroup | null>(null)
  const [rejectReason,  setRejectReason]  = useState('')
  const [acting,        setActing]        = useState(false)
  const toast = useToast()

  const load = useCallback(async () => {
    setLoading(true)
    let q = supabase
      .from('payment_proofs')
      .select('*, orders(restaurant_name)', { count: 'exact' })
      .order('upload_date', { ascending: false })
      .range(page * PAGE_SIZE, (page + 1) * PAGE_SIZE - 1)

    if (filterStatus) q = q.eq('status', filterStatus)

    const { data, count } = await q
    setProofs((data as PaymentProof[]) ?? [])
    setTotal(count ?? 0)
    setLoading(false)
  }, [filterStatus, page])

  useEffect(() => { load() }, [load])

  // Recargar cuando cambia filtro
  useEffect(() => { setPage(0) }, [filterStatus])

  async function approveGroup(group: ProofGroup) {
    setActing(true)
    try {
      if (group.primary.transfer_group_id) {
        const { error } = await supabase.rpc('verify_payment_proof', {
          p_proof_id: group.primary.id,
          p_approve: true,
          p_rejection_reason: null,
        })
        if (error) throw error
      } else {
        for (const item of group.items) {
          const { error } = await supabase.rpc('verify_payment_proof', {
            p_proof_id: item.id,
            p_approve: true,
            p_rejection_reason: null,
          })
          if (error) throw error
        }
      }
      toast.success(
        group.items.length > 1
          ? `Pago consolidado verificado. ${group.items.length} locales recibieron su pedido para alistar.`
          : 'Pago verificado. El pedido avanzó a Aceptado.'
      )
      load()
    } catch (e: any) {
      toast.error(e.message ?? 'Error al verificar')
    } finally {
      setActing(false)
    }
  }

  async function reject() {
    if (!rejectGroup) return
    setActing(true)
    try {
      const reason = rejectReason.trim() || 'No especificado'
      if (rejectGroup.primary.transfer_group_id) {
        const { error } = await supabase.rpc('verify_payment_proof', {
          p_proof_id: rejectGroup.primary.id,
          p_approve: false,
          p_rejection_reason: reason,
        })
        if (error) throw error
      } else {
        for (const item of rejectGroup.items) {
          const { error } = await supabase.rpc('verify_payment_proof', {
            p_proof_id: item.id,
            p_approve: false,
            p_rejection_reason: reason,
          })
          if (error) throw error
        }
      }
      toast.success(
        rejectGroup.items.length > 1
          ? `Transferencia consolidada rechazada (${rejectGroup.items.length} pedidos).`
          : 'Comprobante rechazado.'
      )
      setRejectGroup(null)
      setRejectReason('')
      load()
    } catch (e: any) {
      toast.error(e.message ?? 'Error al rechazar')
    } finally {
      setActing(false)
    }
  }

  const grouped = groupPaymentProofs(proofs)

  const pages = Math.ceil(total / PAGE_SIZE)

  return (
    <div className="animate-in">
      <SectionHeader
        title={`Pagos${total ? ` (${total})` : ''}`}
        description="Revisa y aprueba los comprobantes de transferencia bancaria enviados por los clientes."
      />

      {/* Filtros */}
      <div className="flex gap-2 mb-4 flex-wrap">
        {(['pending', 'verified', 'rejected', ''] as const).map(s => (
          <button
            key={s}
            onClick={() => setFilterStatus(s)}
            className={`px-4 py-1.5 rounded-full text-xs font-semibold border transition-all ${
              filterStatus === s
                ? 'bg-[var(--color-brand-700)] text-white border-[var(--color-brand-700)]'
                : 'bg-transparent text-[var(--color-ink-muted)] border-[var(--color-border)] hover:border-[var(--color-brand-700)]'
            }`}
          >
            {s === '' ? 'Todos' : STATUS_LABEL[s]}
          </button>
        ))}
      </div>

      {/* Tabla */}
      <div className="card overflow-hidden">
        {loading ? (
          <div className="p-5 space-y-3">
            {Array(5).fill(0).map((_, i) => <Skeleton key={i} className="h-14 w-full" />)}
          </div>
        ) : proofs.length === 0 ? (
          <EmptyState
            icon={<Clock size={20} />}
            title="Sin comprobantes"
            description={
              filterStatus === 'pending'
                ? 'No hay pagos pendientes de verificación.'
                : 'No hay comprobantes en este estado.'
            }
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-[var(--color-border)] bg-[var(--color-bg)]">
                  {['Pedido', 'Monto', 'Referencia', 'Fecha', 'Estado', 'Comprobante', ''].map(h => (
                    <th key={h} className="text-left px-4 py-3 text-xs font-semibold text-[var(--color-ink-sub)] uppercase tracking-wide whitespace-nowrap">
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {grouped.map(g => {
                  const p = g.primary
                  const isMulti = g.items.length > 1
                  return (
                  <tr key={g.key} className="border-b border-[var(--color-border)] last:border-0 hover:bg-[var(--color-bg)] transition-colors">
                    {/* Pedido / Locales */}
                    <td className="px-4 py-3">
                      {isMulti ? (
                        <div>
                          <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-bold bg-[#0E5B33] text-[#FFD43B] mb-1">
                            Transferencia única · {g.items.length} locales
                          </span>
                          <p className="text-xs font-semibold text-[var(--color-ink)]">
                            {g.restaurants.join(', ')}
                          </p>
                        </div>
                      ) : (
                        <div>
                          <p className="text-xs font-semibold text-[var(--color-ink)]">{g.restaurants[0]}</p>
                          <span className="font-mono text-[11px] text-[var(--color-ink-sub)]">
                            #{p.order_id.slice(0, 8)}
                          </span>
                        </div>
                      )}
                    </td>

                    {/* Monto */}
                    <td className="px-4 py-3 font-semibold text-[var(--color-ink)]">
                      ${g.totalAmount.toFixed(2)}
                    </td>

                    {/* Referencia */}
                    <td className="px-4 py-3 text-[var(--color-ink-muted)] text-xs">
                      {p.reference_number ?? '—'}
                    </td>

                    {/* Fecha */}
                    <td className="px-4 py-3 text-[var(--color-ink-muted)] text-xs whitespace-nowrap">
                      {new Date(p.upload_date).toLocaleDateString('es', {
                        day: '2-digit', month: 'short', year: 'numeric',
                        hour: '2-digit', minute: '2-digit'
                      })}
                    </td>

                    {/* Estado */}
                    <td className="px-4 py-3">
                      <span className={`inline-flex items-center gap-1.5 px-2 py-0.5 rounded-full text-xs font-medium border ${STATUS_STYLES[p.status]}`}>
                        {p.status === 'pending'  && <Clock size={11} />}
                        {p.status === 'verified' && <CheckCircle size={11} />}
                        {p.status === 'rejected' && <XCircle size={11} />}
                        {STATUS_LABEL[p.status]}
                      </span>
                      {p.status === 'rejected' && p.rejection_reason && (
                        <p className="text-xs text-red-500 mt-0.5 max-w-[160px] truncate" title={p.rejection_reason}>
                          {p.rejection_reason}
                        </p>
                      )}
                    </td>

                    {/* Ver comprobante */}
                    <td className="px-4 py-3">
                      <button
                        type="button"
                        onClick={async () => setPreviewUrl(await signedUrl('payment-proofs', p.image_url))}
                        className="flex items-center gap-1 text-xs font-medium text-[var(--color-brand-700)] hover:underline"
                      >
                        <Eye size={12} /> Ver
                      </button>
                    </td>

                    {/* Acciones */}
                    <td className="px-4 py-3">
                      {p.status === 'pending' && (
                        <div className="flex gap-2">
                          <button
                            type="button"
                            onClick={() => approveGroup(g)}
                            disabled={acting}
                            className="flex items-center gap-1 px-3 py-1 rounded-full text-xs font-semibold bg-green-600 text-white hover:bg-green-700 disabled:opacity-50 transition-colors"
                          >
                            <CheckCircle size={11} /> {isMulti ? `Aprobar los ${g.items.length}` : 'Aprobar'}
                          </button>
                          <button
                            type="button"
                            onClick={() => { setRejectGroup(g); setRejectReason('') }}
                            disabled={acting}
                            className="flex items-center gap-1 px-3 py-1 rounded-full text-xs font-semibold bg-red-500 text-white hover:bg-red-600 disabled:opacity-50 transition-colors"
                          >
                            <XCircle size={11} /> Rechazar
                          </button>
                        </div>
                      )}
                    </td>
                  </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}

        {/* Paginación */}
        {pages > 1 && (
          <div className="flex items-center justify-between px-5 py-3 border-t border-[var(--color-border)]">
            <span className="text-xs text-[var(--color-ink-sub)]">
              {page * PAGE_SIZE + 1}–{Math.min((page + 1) * PAGE_SIZE, total)} de {total}
            </span>
            <div className="flex gap-1">
              <button type="button" disabled={page === 0} onClick={() => setPage(p => p - 1)}
                aria-label="Página anterior" title="Página anterior"
                className="btn-ghost p-1.5 disabled:opacity-40"><ChevronLeft size={15} /></button>
              <span className="px-3 py-1 text-xs text-[var(--color-ink-sub)]">Pág. {page + 1} / {pages}</span>
              <button type="button" disabled={page >= pages - 1} onClick={() => setPage(p => p + 1)}
                aria-label="Página siguiente" title="Página siguiente"
                className="btn-ghost p-1.5 disabled:opacity-40"><ChevronRight size={15} /></button>
            </div>
          </div>
        )}
      </div>

      {/* Modal: previsualizar imagen */}
      {previewUrl && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 backdrop-blur-sm"
          onClick={() => setPreviewUrl(null)}
        >
          <div className="relative max-w-2xl w-full mx-4" onClick={e => e.stopPropagation()}>
            <button
              onClick={() => setPreviewUrl(null)}
              className="absolute -top-10 right-0 text-white hover:text-gray-300 text-sm flex items-center gap-1"
            >
              <XCircle size={18} /> Cerrar
            </button>
            <img
              src={previewUrl}
              alt="Comprobante de pago"
              className="w-full rounded-2xl shadow-2xl max-h-[80vh] object-contain"
            />
          </div>
        </div>
      )}

      {/* Modal: motivo de rechazo */}
      {rejectGroup && (
        <div role="dialog" aria-modal="true" className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 backdrop-blur-sm">
          <div className="card p-6 w-full max-w-md mx-4 animate-in">
            <div className="flex items-center gap-2 mb-4">
              <AlertCircle size={18} className="text-red-500" />
              <h2 className="font-display font-bold text-lg text-[var(--color-ink)]">Rechazar comprobante</h2>
            </div>
            <p className="text-sm text-[var(--color-ink-muted)] mb-4">
              Indica el motivo del rechazo. El cliente verá este mensaje.
            </p>
            <textarea
              value={rejectReason}
              onChange={e => setRejectReason(e.target.value)}
              placeholder="Ej: El monto no coincide con el total del pedido"
              rows={3}
              className="input w-full resize-none mb-4"
            />
            <div className="flex gap-3 justify-end">
              <button
                type="button"
                onClick={() => { setRejectGroup(null); setRejectReason('') }}
                className="btn-ghost"
              >
                Cancelar
              </button>
              <button
                onClick={reject}
                disabled={acting}
                className="flex items-center gap-2 px-4 py-2 rounded-[var(--radius-md)] bg-red-500 text-white text-sm font-semibold hover:bg-red-600 disabled:opacity-50 transition-colors"
              >
                {acting
                  ? <span className="w-4 h-4 border-2 border-white border-t-transparent rounded-full animate-spin" />
                  : <XCircle size={15} />
                }
                Confirmar rechazo
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
