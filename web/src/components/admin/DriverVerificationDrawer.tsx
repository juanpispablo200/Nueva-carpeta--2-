import { useEffect, useState } from 'react'
import { X, CheckCircle2, AlertTriangle, Send, ShieldCheck, Ban, RotateCcw, ExternalLink, FileText } from 'lucide-react'
import { supabase } from '../../lib/supabase'
import { useToast } from '../common/ToastContext'

export interface DriverVerifProfile {
  id: string
  full_name?: string | null
  phone?: string | null
  is_active?: boolean
  is_available?: boolean
  estado_verificacion?: string | null
  motivo_verificacion?: string | null
}

interface DriverDocRow {
  id: string
  repartidor_id: string
  tipo: 'cedula' | 'licencia' | 'matricula'
  ruta_storage: string
  estado: 'subido' | 'aprobado' | 'correccion'
  mensaje_admin?: string | null
  actualizado_en: string
}

interface VerifMsgRow {
  id: string
  repartidor_id: string
  documento_tipo?: string | null
  autor: 'admin' | 'repartidor'
  tipo: 'texto_admin' | 'aviso_resubida'
  contenido: string
  leido: boolean
  creado_en: string
}

const DOC_LABELS: Record<'cedula' | 'licencia' | 'matricula', string> = {
  cedula: 'Cédula de identidad',
  licencia: 'Licencia de conducir',
  matricula: 'Matrícula de la moto',
}

export const VERIF_BADGE: Record<string, { label: string; cls: string }> = {
  pendiente:   { label: 'Pendiente',   cls: 'bg-gray-100 text-gray-700 border-gray-300' },
  en_revision: { label: 'En revisión', cls: 'bg-amber-100 text-amber-900 border-amber-300' },
  correccion:  { label: 'Corrección',  cls: 'bg-orange-100 text-orange-900 border-orange-300' },
  activo:      { label: 'Activo',      cls: 'bg-emerald-100 text-emerald-900 border-emerald-300' },
  rechazado:   { label: 'Rechazado',   cls: 'bg-red-100 text-red-800 border-red-300' },
  suspendido:  { label: 'Suspendido',  cls: 'bg-red-900 text-white border-red-950' },
}

export default function DriverVerificationDrawer({
  driver,
  onClose,
  onUpdated,
}: {
  driver: DriverVerifProfile
  onClose: () => void
  onUpdated: () => void
}) {
  const toast = useToast()
  const [estado, setEstado] = useState(driver.estado_verificacion || 'pendiente')
  const [motivo, setMotivo] = useState(driver.motivo_verificacion || '')
  const [docs, setDocs] = useState<DriverDocRow[]>([])
  const [signedUrls, setSignedUrls] = useState<Record<string, string>>({})
  const [msgs, setMsgs] = useState<VerifMsgRow[]>([])
  const [msgText, setMsgText] = useState('')
  const [msgDocTipo, setMsgDocTipo] = useState<string>('')
  const [fixNotes, setFixNotes] = useState<Record<string, string>>({})
  const [actionMotivo, setActionMotivo] = useState('')
  const [busy, setBusy] = useState(false)
  const [lightboxUrl, setLightboxUrl] = useState<string | null>(null)

  async function loadAll() {
    const [{ data: profData }, { data: docData }, { data: msgData }] = await Promise.all([
      supabase.from('profiles').select('estado_verificacion, motivo_verificacion').eq('id', driver.id).single(),
      supabase.from('documentos_repartidor').select('*').eq('repartidor_id', driver.id),
      supabase.from('mensajes_verificacion').select('*').eq('repartidor_id', driver.id).order('creado_en', { ascending: true }),
    ])
    if (profData) {
      setEstado(profData.estado_verificacion || 'pendiente')
      setMotivo(profData.motivo_verificacion || '')
    }
    const list = (docData as DriverDocRow[]) || []
    setDocs(list)
    setMsgs((msgData as VerifMsgRow[]) || [])

    // Marcar avisos del repartidor como leídos
    await supabase
      .from('mensajes_verificacion')
      .update({ leido: true })
      .eq('repartidor_id', driver.id)
      .eq('autor', 'repartidor')
      .eq('leido', false)

    // Generar URLs firmadas de corta duración (5 min) sin registrarlas en logs
    const urls: Record<string, string> = {}
    for (const d of list) {
      const { data } = await supabase.storage.from('driver-documents').createSignedUrl(d.ruta_storage, 300)
      if (data?.signedUrl) urls[d.tipo] = data.signedUrl
    }
    setSignedUrls(urls)
  }

  useEffect(() => {
    loadAll()
    const ch = supabase
      .channel(`admin-verif-${driver.id}`)
      .on('postgres_changes', { event: '*', schema: 'public', table: 'mensajes_verificacion', filter: `repartidor_id=eq.${driver.id}` }, () => loadAll())
      .on('postgres_changes', { event: '*', schema: 'public', table: 'documentos_repartidor', filter: `repartidor_id=eq.${driver.id}` }, () => loadAll())
      .subscribe()
    const poll = setInterval(() => { loadAll() }, 5000)
    return () => {
      clearInterval(poll)
      supabase.removeChannel(ch)
    }
  }, [driver.id])

  const docsByTipo = Object.fromEntries(docs.map(d => [d.tipo, d])) as Partial<Record<'cedula' | 'licencia' | 'matricula', DriverDocRow>>
  const approvedCount = (['cedula', 'licencia', 'matricula'] as const).filter(t => docsByTipo[t]?.estado === 'aprobado').length
  const threadOpen = true
  const badge = VERIF_BADGE[estado] || VERIF_BADGE.pendiente

  async function aprobarDoc(tipo: 'cedula' | 'licencia' | 'matricula') {
    setBusy(true)
    const { error } = await supabase.rpc('admin_aprobar_documento', { p_repartidor_id: driver.id, p_tipo: tipo })
    setBusy(false)
    if (error) { toast.error(error.message); return }
    toast.success(`${DOC_LABELS[tipo]} aprobado`)
    await loadAll()
    onUpdated()
  }

  async function pedirCorreccion(tipo: 'cedula' | 'licencia' | 'matricula') {
    const note = (fixNotes[tipo] || '').trim()
    if (note.length < 3) { toast.error('Escribe qué debe corregir el repartidor'); return }
    setBusy(true)
    const { error } = await supabase.rpc('admin_pedir_correccion_documento', {
      p_repartidor_id: driver.id,
      p_tipo: tipo,
      p_mensaje: note,
    })
    setBusy(false)
    if (error) { toast.error(error.message); return }
    setFixNotes(prev => ({ ...prev, [tipo]: '' }))
    toast.success('Corrección solicitada al repartidor')
    await loadAll()
    onUpdated()
  }

  async function enviarMensaje(e: React.FormEvent) {
    e.preventDefault()
    if (!msgText.trim() || !threadOpen) return
    setBusy(true)
    const { error } = await supabase.from('mensajes_verificacion').insert({
      repartidor_id: driver.id,
      documento_tipo: msgDocTipo || null,
      autor: 'admin',
      tipo: 'texto_admin',
      contenido: msgText.trim(),
      leido: false,
    })
    setBusy(false)
    if (error) { toast.error(error.message); return }
    setMsgText('')
    setMsgDocTipo('')
    await loadAll()
  }

  async function activarRepartidor() {
    setBusy(true)
    const { error } = await supabase.rpc('admin_activar_repartidor', { p_repartidor_id: driver.id })
    setBusy(false)
    if (error) { toast.error(error.message); return }
    toast.success('Repartidor activado. Ya puede conectarse en Jagoo Rider.')
    await loadAll()
    onUpdated()
  }

  async function rechazarOSuspender(mode: 'rechazar' | 'suspender') {
    if (actionMotivo.trim().length < 3) { toast.error('Ingresa un motivo obligatorio'); return }
    setBusy(true)
    const rpc = mode === 'rechazar' ? 'admin_rechazar_repartidor' : 'admin_suspender_repartidor'
    const { error } = await supabase.rpc(rpc, { p_repartidor_id: driver.id, p_motivo: actionMotivo.trim() })
    setBusy(false)
    if (error) { toast.error(error.message); return }
    setActionMotivo('')
    toast.success(mode === 'rechazar' ? 'Repartidor rechazado' : 'Repartidor suspendido')
    await loadAll()
    onUpdated()
  }

  async function reactivarRepartidor() {
    setBusy(true)
    const { error } = await supabase.rpc('admin_reactivar_repartidor', { p_repartidor_id: driver.id })
    setBusy(false)
    if (error) { toast.error(error.message); return }
    toast.success('Repartidor reactivado')
    await loadAll()
    onUpdated()
  }

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-black/45">
      <div className="w-full max-w-2xl bg-white h-full overflow-y-auto shadow-2xl flex flex-col">
        {/* Header */}
        <div className="sticky top-0 z-10 bg-[#00AF57] text-white px-6 py-4 flex items-center justify-between">
          <div>
            <h2 className="text-lg font-bold">{driver.full_name || 'Repartidor'}</h2>
            <p className="text-xs text-emerald-100">{driver.phone || 'Sin teléfono'} · {approvedCount} de 3 documentos aprobados</p>
          </div>
          <div className="flex items-center gap-3">
            <span className={`px-3 py-1 rounded-full text-xs font-bold border ${badge.cls}`}>{badge.label}</span>
            <button onClick={onClose} className="p-2 rounded-full hover:bg-white/15" aria-label="Cerrar detalle">
              <X size={20} />
            </button>
          </div>
        </div>

        <div className="p-6 space-y-6 flex-1">
          {motivo && (
            <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-sm text-red-900">
              <strong>Motivo registrado:</strong> {motivo}
            </div>
          )}

          {/* 3 Documentos */}
          <section className="space-y-3">
            <h3 className="font-bold text-gray-900 flex items-center gap-2">
              <FileText size={17} className="text-[#00AF57]" /> Documentos del repartidor
            </h3>
            <div className="grid grid-cols-1 gap-4">
              {(['cedula', 'licencia', 'matricula'] as const).map(tipo => {
                const doc = docsByTipo[tipo]
                const url = signedUrls[tipo]
                return (
                  <div key={tipo} className="border rounded-2xl p-4 bg-gray-50/70 space-y-3">
                    <div className="flex items-center justify-between">
                      <span className="font-bold text-sm text-gray-900">{DOC_LABELS[tipo]}</span>
                      <span className={`px-2.5 py-0.5 rounded-full text-xs font-bold ${
                        doc?.estado === 'aprobado' ? 'bg-emerald-100 text-emerald-900' :
                        doc?.estado === 'correccion' ? 'bg-orange-100 text-orange-900' :
                        doc?.estado === 'subido' ? 'bg-amber-100 text-amber-900' :
                        'bg-gray-200 text-gray-700'
                      }`}>
                        {doc?.estado === 'aprobado' ? 'Aprobado' :
                         doc?.estado === 'correccion' ? 'Corregir' :
                         doc?.estado === 'subido' ? 'Subido' : 'Sin subir'}
                      </span>
                    </div>

                    {url ? (
                      <div className="relative group">
                        <img
                          src={url}
                          alt={DOC_LABELS[tipo]}
                          onClick={() => setLightboxUrl(url)}
                          className="w-full h-44 object-cover rounded-xl border cursor-zoom-in bg-white"
                        />
                        <button
                          type="button"
                          onClick={() => setLightboxUrl(url)}
                          className="absolute bottom-2 right-2 bg-black/70 text-white text-xs px-2.5 py-1 rounded-full flex items-center gap-1"
                        >
                          <ExternalLink size={12} /> Ampliar
                        </button>
                      </div>
                    ) : (
                      <div className="h-24 rounded-xl border border-dashed border-gray-300 flex items-center justify-center text-xs text-gray-500">
                        El repartidor aún no ha subido este documento
                      </div>
                    )}

                    {doc && (
                      <div className="space-y-2">
                        <div className="flex flex-wrap gap-2">
                          <button
                            type="button"
                            disabled={busy || doc.estado === 'aprobado'}
                            onClick={() => aprobarDoc(tipo)}
                            className="px-4 py-2 rounded-xl bg-[#00AF57] text-white text-xs font-bold disabled:opacity-40 flex items-center gap-1.5"
                          >
                            <CheckCircle2 size={15} /> Aprobar
                          </button>
                          <input
                            type="text"
                            value={fixNotes[tipo] || ''}
                            onChange={e => setFixNotes(prev => ({ ...prev, [tipo]: e.target.value }))}
                            placeholder="Ej. Foto borrosa, vuelve a tomarla"
                            className="flex-1 min-w-[180px] border rounded-xl px-3 py-2 text-xs bg-white"
                          />
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() => pedirCorreccion(tipo)}
                            className="px-3 py-2 rounded-xl bg-orange-600 text-white text-xs font-bold disabled:opacity-40 flex items-center gap-1.5"
                          >
                            <AlertTriangle size={14} /> Pedir corrección
                          </button>
                        </div>
                      </div>
                    )}
                  </div>
                )
              })}
            </div>
          </section>

          {/* Mensajería en tiempo real */}
          <section className="space-y-3 border-t pt-4">
            <h3 className="font-bold text-gray-900">
              Mensajería de verificación {!threadOpen && <span className="text-xs font-normal text-gray-500">(Solo lectura — hilo cerrado)</span>}
            </h3>
            <div className="space-y-2 max-h-60 overflow-y-auto p-3 rounded-xl bg-gray-50 border">
              {msgs.length === 0 && <p className="text-xs text-gray-500">Sin mensajes aún.</p>}
              {msgs.map(m => (
                <div
                  key={m.id}
                  className={`p-2.5 rounded-xl text-xs ${
                    m.autor === 'admin' ? 'bg-emerald-50 border border-emerald-200 ml-6' : 'bg-amber-50 border border-amber-200 mr-6'
                  }`}
                >
                  <div className="font-bold text-[11px] mb-0.5 text-gray-700">
                    {m.autor === 'admin' ? 'Admin' : driver.full_name || 'Repartidor'}
                    {m.documento_tipo ? ` · ${m.documento_tipo.toUpperCase()}` : ''}
                  </div>
                  <p className="text-gray-900">{m.contenido}</p>
                </div>
              ))}
            </div>
            {threadOpen && (
              <form onSubmit={enviarMensaje} className="flex flex-wrap gap-2">
                <select
                  value={msgDocTipo}
                  onChange={e => setMsgDocTipo(e.target.value)}
                  className="border rounded-xl px-2.5 py-2 text-xs bg-white"
                >
                  <option value="">General</option>
                  <option value="cedula">Cédula</option>
                  <option value="licencia">Licencia</option>
                  <option value="matricula">Matrícula</option>
                </select>
                <input
                  type="text"
                  value={msgText}
                  onChange={e => setMsgText(e.target.value)}
                  placeholder="Escribe una indicación al repartidor..."
                  className="flex-1 min-w-[200px] border rounded-xl px-3 py-2 text-xs"
                />
                <button
                  type="submit"
                  disabled={busy || !msgText.trim()}
                  className="px-4 py-2 rounded-xl bg-[#00AF57] text-white text-xs font-bold flex items-center gap-1 disabled:opacity-40"
                >
                  <Send size={14} /> Enviar
                </button>
              </form>
            )}
          </section>

          {/* Acciones de estado */}
          <section className="space-y-3 border-t pt-4">
            <h3 className="font-bold text-gray-900">Acciones de estado</h3>
            <div className="flex flex-wrap gap-2">
              {estado !== 'activo' && estado !== 'suspendido' && (
                <button
                  type="button"
                  disabled={busy || approvedCount < 3}
                  onClick={activarRepartidor}
                  className="px-4 py-2.5 rounded-xl bg-[#E5A800] hover:bg-[#CC9600] text-[#111815] font-extrabold text-sm disabled:opacity-40 flex items-center gap-1.5 transition-colors"
                >
                  <ShieldCheck size={16} /> Activar repartidor ({approvedCount}/3 aprobados)
                </button>
              )}
              {estado === 'suspendido' && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={reactivarRepartidor}
                  className="px-4 py-2.5 rounded-xl bg-[#00AF57] text-white font-bold text-sm flex items-center gap-1.5"
                >
                  <RotateCcw size={15} /> Reactivar repartidor
                </button>
              )}
            </div>

            <div className="flex flex-wrap gap-2 items-center">
              <input
                type="text"
                value={actionMotivo}
                onChange={e => setActionMotivo(e.target.value)}
                placeholder="Motivo obligatorio para rechazar o suspender..."
                className="flex-1 min-w-[220px] border rounded-xl px-3 py-2 text-xs"
              />
              {estado !== 'activo' && estado !== 'rechazado' && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => rechazarOSuspender('rechazar')}
                  className="px-3.5 py-2 rounded-xl bg-red-600 text-white text-xs font-bold flex items-center gap-1"
                >
                  <Ban size={14} /> Rechazar
                </button>
              )}
              {estado === 'activo' && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => rechazarOSuspender('suspender')}
                  className="px-3.5 py-2 rounded-xl bg-red-900 text-white text-xs font-bold flex items-center gap-1"
                >
                  <Ban size={14} /> Suspender
                </button>
              )}
            </div>
          </section>
        </div>
      </div>

      {/* Lightbox para ampliar foto */}
      {lightboxUrl && (
        <div
          className="fixed inset-0 z-[60] bg-black/85 flex items-center justify-center p-6"
          onClick={() => setLightboxUrl(null)}
        >
          <img src={lightboxUrl} alt="Documento ampliado" className="max-w-full max-h-full rounded-xl shadow-2xl" />
        </div>
      )}
    </div>
  )
}
