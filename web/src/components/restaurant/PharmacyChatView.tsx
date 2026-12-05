import { useEffect, useState } from 'react'
import { MessageSquare, Send, Plus, Trash2, CheckCircle2, Clock } from 'lucide-react'
import { supabase } from '../../lib/supabase'

interface ConvRow {
  id: string
  pedido_id?: string | null
  cliente_id: string
  negocio_id: string
  estado: 'en_conversacion' | 'confirmado' | 'expirado' | 'cancelado'
  creado_en: string
}

interface MsgRow {
  id: string
  conversacion_id: string
  autor_id: string
  tipo: 'texto' | 'lista_cliente' | 'propuesta' | 'sistema'
  contenido: Record<string, unknown>
  creado_en: string
}

interface PropuestaRow {
  id: string
  version: number
  items: ProposalItem[]
  subtotal: number
  envio: number
  total: number
  acepta_cliente: boolean
  acepta_negocio: boolean
  estado: 'activa' | 'reemplazada' | 'aceptada' | 'expirada'
  expira_en: string
}

interface ProposalItem {
  nombre: string
  cantidad: number
  precio_unitario: number
  disponible: boolean
}

export default function PharmacyChatView({ restaurantId, deliveryFee }: { restaurantId: string; deliveryFee: number }) {
  const [convs, setConvs] = useState<ConvRow[]>([])
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [msgs, setMsgs] = useState<MsgRow[]>([])
  const [propuestas, setPropuestas] = useState<PropuestaRow[]>([])
  const [textInput, setTextInput] = useState('')
  const [items, setItems] = useState<ProposalItem[]>([
    { nombre: '', cantidad: 1, precio_unitario: 0, disponible: true },
  ])
  const [envio, setEnvio] = useState(deliveryFee || 1.5)
  const [sending, setSending] = useState(false)
  const [notice, setNotice] = useState<string | null>(null)

  async function loadConvs() {
    const { data } = await supabase
      .from('conversaciones')
      .select('*')
      .eq('negocio_id', restaurantId)
      .order('creado_en', { ascending: false })
      .limit(40)
    const list = (data as ConvRow[]) || []
    setConvs(list)
    if (!selectedId && list.length > 0) setSelectedId(list[0].id)
  }

  async function loadThread(convId: string) {
    const [{ data: m }, { data: p }] = await Promise.all([
      supabase.from('mensajes').select('*').eq('conversacion_id', convId).order('creado_en', { ascending: true }),
      supabase.from('propuestas').select('*').eq('conversacion_id', convId).order('version', { ascending: false }),
    ])
    setMsgs((m as MsgRow[]) || [])
    setPropuestas((p as PropuestaRow[]) || [])
  }

  useEffect(() => {
    loadConvs()
    const ch = supabase
      .channel(`pharma-convs-${restaurantId}`)
      .on('postgres_changes', { event: '*', schema: 'public', table: 'conversaciones', filter: `negocio_id=eq.${restaurantId}` }, () => loadConvs())
      .subscribe()
    const poll = setInterval(() => { loadConvs() }, 5000)
    return () => {
      clearInterval(poll)
      supabase.removeChannel(ch)
    }
  }, [restaurantId])

  useEffect(() => {
    if (!selectedId) return
    loadThread(selectedId)
    const ch = supabase
      .channel(`pharma-thread-${selectedId}`)
      .on('postgres_changes', { event: '*', schema: 'public', table: 'mensajes', filter: `conversacion_id=eq.${selectedId}` }, () => loadThread(selectedId))
      .on('postgres_changes', { event: '*', schema: 'public', table: 'propuestas', filter: `conversacion_id=eq.${selectedId}` }, () => loadThread(selectedId))
      .subscribe()
    const poll = setInterval(() => { loadThread(selectedId) }, 5000)
    return () => {
      clearInterval(poll)
      supabase.removeChannel(ch)
    }
  }, [selectedId])

  const activeConv = convs.find(c => c.id === selectedId) || null
  const subtotal = items.reduce((s, it) => s + (it.disponible ? (Number(it.precio_unitario) || 0) * Math.max(1, Number(it.cantidad) || 1) : 0), 0)
  const total = subtotal + (Number(envio) || 0)

  async function sendText(e: React.FormEvent) {
    e.preventDefault()
    if (!selectedId || !textInput.trim()) return
    setSending(true)
    const { data: u } = await supabase.auth.getUser()
    await supabase.from('mensajes').insert({
      conversacion_id: selectedId,
      autor_id: u.user?.id,
      tipo: 'texto',
      contenido: { texto: textInput.trim() },
    })
    setTextInput('')
    setSending(false)
    await loadThread(selectedId)
  }

  async function sendProposal() {
    if (!selectedId) return
    const valid = items.filter(it => it.nombre.trim().length > 0)
    if (valid.length === 0) { setNotice('Agrega al menos un producto a la propuesta'); return }
    setSending(true)
    setNotice(null)
    const { error } = await supabase.rpc('enviar_propuesta_farmacia', {
      p_conversacion_id: selectedId,
      p_items: valid,
      p_envio: Number(envio) || 0,
    })
    setSending(false)
    if (error) { setNotice(error.message); return }
    setNotice('Propuesta enviada al cliente (vigente 10 min).')
    await loadThread(selectedId)
  }

  return (
    <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
      {/* Lista de conversaciones */}
      <div className="bg-white rounded-2xl border p-4 space-y-2">
        <h3 className="font-bold text-[#0B5D2E] flex items-center gap-2">
          <MessageSquare size={18} /> Chats con clientes ({convs.length})
        </h3>
        {convs.length === 0 && (
          <p className="text-xs text-gray-500 py-6 text-center">No hay chats de farmacia aún.</p>
        )}
        {convs.map(c => (
          <button
            key={c.id}
            type="button"
            onClick={() => setSelectedId(c.id)}
            className={`w-full text-left p-3 rounded-xl border transition ${
              c.id === selectedId ? 'bg-emerald-50 border-[#0B5D2E]' : 'bg-white hover:bg-gray-50'
            }`}
          >
            <div className="flex items-center justify-between">
              <span className="font-bold text-xs text-gray-900">Chat #{c.id.slice(0, 6)}</span>
              <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                c.estado === 'confirmado' ? 'bg-emerald-100 text-emerald-900' :
                c.estado === 'expirado' ? 'bg-red-100 text-red-800' :
                'bg-amber-100 text-amber-900'
              }`}>
                {c.estado}
              </span>
            </div>
            <p className="text-[11px] text-gray-500 mt-1">{new Date(c.creado_en).toLocaleString()}</p>
          </button>
        ))}
      </div>

      {/* Hilo + constructor de propuesta */}
      <div className="lg:col-span-2 bg-white rounded-2xl border p-4 flex flex-col gap-4">
        {!activeConv ? (
          <p className="text-sm text-gray-500 py-10 text-center">Selecciona una conversación para responder.</p>
        ) : (
          <>
            <div className="p-3 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-900">
              <strong>Recordatorio sanitario:</strong> Para medicamentos que requieran receta médica, valida la receta con el cliente antes de confirmar la propuesta.
            </div>

            {/* Mensajes */}
            <div className="space-y-2 max-h-72 overflow-y-auto p-3 rounded-xl bg-gray-50 border">
              {msgs.map(m => (
                <div key={m.id} className="p-2.5 rounded-xl bg-white border text-xs">
                  <span className="font-bold text-[10px] uppercase text-[#0B5D2E]">{m.tipo}</span>
                  <p className="text-gray-900 mt-0.5 whitespace-pre-line">
                    {typeof m.contenido?.texto === 'string'
                      ? m.contenido.texto
                      : m.tipo === 'propuesta'
                        ? `Propuesta v${m.contenido?.version} · Total $${Number(m.contenido?.total || 0).toFixed(2)}`
                        : JSON.stringify(m.contenido)}
                  </p>
                </div>
              ))}
            </div>

            {/* Propuestas emitidas */}
            {propuestas.length > 0 && (
              <div className="space-y-2">
                {propuestas.slice(0, 2).map(p => (
                  <div key={p.id} className={`p-3 rounded-xl border text-xs ${p.estado === 'aceptada' ? 'bg-emerald-50 border-emerald-300' : 'bg-gray-50'}`}>
                    <div className="flex items-center justify-between font-bold">
                      <span>Propuesta v{p.version} · ${Number(p.total).toFixed(2)}</span>
                      <span className="flex items-center gap-1">
                        {p.estado === 'aceptada' ? <CheckCircle2 size={14} className="text-emerald-700" /> : <Clock size={14} className="text-amber-700" />}
                        {p.estado.toUpperCase()}
                      </span>
                    </div>
                    <p className="text-[11px] text-gray-600 mt-1">
                      Farmacia: {p.acepta_negocio ? 'De acuerdo ✓' : 'Pendiente'} · Cliente: {p.acepta_cliente ? 'De acuerdo ✓' : 'Esperando'}
                    </p>
                  </div>
                ))}
              </div>
            )}

            {/* Enviar texto libre */}
            {activeConv.estado === 'en_conversacion' && (
              <>
                <form onSubmit={sendText} className="flex gap-2">
                  <input
                    value={textInput}
                    onChange={e => setTextInput(e.target.value)}
                    placeholder="Responder al cliente o sugerir alternativa..."
                    className="flex-1 border rounded-xl px-3 py-2 text-xs"
                  />
                  <button
                    type="submit"
                    disabled={sending || !textInput.trim()}
                    className="px-4 py-2 rounded-xl bg-[#0B5D2E] text-white text-xs font-bold flex items-center gap-1"
                  >
                    <Send size={14} /> Enviar
                  </button>
                </form>

                {/* Constructor de propuesta rápida: Sí tengo ($precio) / No tengo */}
                <div className="border-t pt-3 space-y-2">
                  <div className="flex items-center justify-between">
                    <h4 className="font-bold text-xs text-gray-900">Armar propuesta (Sí tengo / No tengo)</h4>
                    <button
                      type="button"
                      onClick={() => setItems(prev => [...prev, { nombre: '', cantidad: 1, precio_unitario: 0, disponible: true }])}
                      className="text-xs font-bold text-[#0B5D2E] flex items-center gap-1"
                    >
                      <Plus size={14} /> Agregar producto
                    </button>
                  </div>
                  {items.map((it, idx) => (
                    <div key={idx} className="grid grid-cols-12 gap-2 items-center">
                      <input
                        value={it.nombre}
                        onChange={e => setItems(prev => prev.map((x, i) => i === idx ? { ...x, nombre: e.target.value } : x))}
                        placeholder="Ej. Paracetamol 500mg"
                        className="col-span-5 border rounded-lg px-2 py-1.5 text-xs"
                      />
                      <input
                        type="number"
                        min={1}
                        value={it.cantidad}
                        onChange={e => setItems(prev => prev.map((x, i) => i === idx ? { ...x, cantidad: Number(e.target.value) } : x))}
                        className="col-span-2 border rounded-lg px-2 py-1.5 text-xs"
                      />
                      <input
                        type="number"
                        step="0.05"
                        min={0}
                        disabled={!it.disponible}
                        value={it.precio_unitario}
                        onChange={e => setItems(prev => prev.map((x, i) => i === idx ? { ...x, precio_unitario: Number(e.target.value) } : x))}
                        placeholder="$"
                        className="col-span-2 border rounded-lg px-2 py-1.5 text-xs disabled:bg-gray-100"
                      />
                      <button
                        type="button"
                        onClick={() => setItems(prev => prev.map((x, i) => i === idx ? { ...x, disponible: !x.disponible } : x))}
                        className={`col-span-2 py-1.5 rounded-lg text-[11px] font-bold ${
                          it.disponible ? 'bg-emerald-100 text-emerald-900' : 'bg-red-100 text-red-800'
                        }`}
                      >
                        {it.disponible ? 'Sí tengo' : 'No tengo'}
                      </button>
                      <button
                        type="button"
                        onClick={() => setItems(prev => prev.filter((_, i) => i !== idx))}
                        className="col-span-1 text-red-600 flex justify-center"
                        aria-label="Quitar producto"
                      >
                        <Trash2 size={14} />
                      </button>
                    </div>
                  ))}
                  <div className="flex flex-wrap items-center justify-between gap-2 pt-2">
                    <div className="flex items-center gap-2 text-xs">
                      <span>Envío ($):</span>
                      <input
                        type="number"
                        step="0.25"
                        min={0}
                        value={envio}
                        onChange={e => setEnvio(Number(e.target.value))}
                        className="w-20 border rounded-lg px-2 py-1 text-xs"
                      />
                      <span className="font-bold text-[#0B5D2E]">Total: ${total.toFixed(2)}</span>
                    </div>
                    <button
                      type="button"
                      disabled={sending}
                      onClick={sendProposal}
                      className="px-4 py-2 rounded-xl bg-[#FFD600] text-[#0B5D2E] font-extrabold text-xs"
                    >
                      Enviar propuesta (De acuerdo)
                    </button>
                  </div>
                  {notice && <p className="text-xs font-semibold text-[#0B5D2E]">{notice}</p>}
                </div>
              </>
            )}
          </>
        )}
      </div>
    </div>
  )
}
