import { useEffect, useMemo, useRef, useState } from 'react'
import { MessageSquare, Send, Store, X } from 'lucide-react'
import { supabase } from '../../lib/supabase'

interface BizItem {
  id: string
  name: string
  business_type?: string
}

interface AdminBizMsg {
  id: string
  restaurant_id: string
  autor: 'admin' | 'restaurant'
  contenido: string
  leido: boolean
  creado_en: string
}

export default function AdminBusinessChatWidget() {
  const [open, setOpen] = useState(false)
  const [businesses, setBusinesses] = useState<BizItem[]>([])
  const [msgs, setMsgs] = useState<AdminBizMsg[]>([])
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [input, setInput] = useState('')
  const [sending, setSending] = useState(false)
  const endRef = useRef<HTMLDivElement>(null)

  async function loadAll() {
    const [{ data: bizData }, { data: msgData }] = await Promise.all([
      supabase.from('restaurants').select('id, name, business_type').eq('is_active', true).order('name'),
      supabase.from('mensajes_admin_negocio').select('*').order('creado_en', { ascending: true }).limit(400),
    ])
    const bizList = (bizData as BizItem[]) || []
    setBusinesses(bizList)
    setMsgs((msgData as AdminBizMsg[]) || [])
    if (!selectedId && bizList.length > 0) setSelectedId(bizList[0].id)
  }

  async function markBizRead(restId: string) {
    await supabase
      .from('mensajes_admin_negocio')
      .update({ leido: true })
      .eq('restaurant_id', restId)
      .eq('autor', 'restaurant')
      .eq('leido', false)
  }

  useEffect(() => {
    loadAll()
    const ch = supabase
      .channel('admin-all-biz-chat')
      .on('postgres_changes', { event: '*', schema: 'public', table: 'mensajes_admin_negocio' }, () => { loadAll() })
      .subscribe()
    const poll = setInterval(() => { loadAll() }, 6000)
    return () => {
      clearInterval(poll)
      supabase.removeChannel(ch)
    }
  }, [])

  const unreadByBiz = useMemo(() => {
    const map = new Map<string, number>()
    for (const m of msgs) {
      if (m.autor === 'restaurant' && !m.leido) {
        map.set(m.restaurant_id, (map.get(m.restaurant_id) ?? 0) + 1)
      }
    }
    return map
  }, [msgs])

  const totalUnread = useMemo(
    () => Array.from(unreadByBiz.values()).reduce((a, b) => a + b, 0),
    [unreadByBiz]
  )

  const sortedBusinesses = useMemo(() => {
    return [...businesses].sort((a, b) => {
      const ua = unreadByBiz.get(a.id) ?? 0
      const ub = unreadByBiz.get(b.id) ?? 0
      if (ub !== ua) return ub - ua
      return a.name.localeCompare(b.name)
    })
  }, [businesses, unreadByBiz])

  const threadMsgs = useMemo(
    () => msgs.filter(m => m.restaurant_id === selectedId),
    [msgs, selectedId]
  )

  const selectedBiz = businesses.find(b => b.id === selectedId) || null

  useEffect(() => {
    if (open && selectedId) {
      if ((unreadByBiz.get(selectedId) ?? 0) > 0) {
        markBizRead(selectedId).then(() => loadAll())
      }
      setTimeout(() => endRef.current?.scrollIntoView({ behavior: 'smooth' }), 60)
    }
  }, [open, selectedId, threadMsgs.length])

  async function handleSend(e: React.FormEvent) {
    e.preventDefault()
    const text = input.trim()
    if (!selectedId || !text || sending) return
    setSending(true)
    const { error } = await supabase.from('mensajes_admin_negocio').insert({
      restaurant_id: selectedId,
      autor: 'admin',
      contenido: text,
      leido: false,
    })
    setSending(false)
    if (!error) {
      setInput('')
      await loadAll()
    }
  }

  return (
    <>
      {!open && (
        <button
          type="button"
          onClick={() => setOpen(true)}
          aria-label="Abrir chat con negocios"
          className="fixed bottom-5 right-5 z-40 flex items-center gap-2 px-4 py-3 rounded-full bg-[#00AF57] text-white shadow-xl border border-[#FFD60A]/50 hover:bg-[#008A44] transition font-bold text-sm"
        >
          <MessageSquare size={18} className="text-[#FFD60A]" />
          <span>Chat Negocios</span>
          {totalUnread > 0 && (
            <span className="ml-0.5 px-2 py-0.5 rounded-full bg-red-600 text-white text-xs font-extrabold">
              {totalUnread}
            </span>
          )}
        </button>
      )}

      {open && (
        <div className="fixed bottom-5 right-5 z-50 w-[560px] max-w-[calc(100vw-2rem)] h-[440px] max-h-[80vh] bg-white rounded-2xl shadow-2xl border border-[#DCE8E0] overflow-hidden flex flex-col">
          {/* Cabecera */}
          <div className="bg-[#00AF57] text-white px-4 py-3 flex items-center justify-between shrink-0">
            <div className="flex items-center gap-2">
              <MessageSquare size={18} className="text-[#FFD60A]" />
              <span className="font-bold text-sm">Mensajería con Negocios ({businesses.length})</span>
            </div>
            <button
              type="button"
              onClick={() => setOpen(false)}
              aria-label="Cerrar chat con negocios"
              className="p-1.5 rounded-lg hover:bg-white/15 transition"
            >
              <X size={16} />
            </button>
          </div>

          <div className="flex-1 flex min-h-0">
            {/* Lista de locales */}
            <div className="w-44 sm:w-48 border-r border-gray-200 overflow-y-auto bg-gray-50 p-2 space-y-1 shrink-0">
              {sortedBusinesses.map(b => {
                const u = unreadByBiz.get(b.id) ?? 0
                const active = b.id === selectedId
                return (
                  <button
                    key={b.id}
                    type="button"
                    onClick={() => setSelectedId(b.id)}
                    className={`w-full text-left px-2.5 py-2 rounded-xl text-xs transition flex items-center justify-between gap-1 ${
                      active
                        ? 'bg-[#00AF57] text-white font-bold'
                        : 'bg-white text-gray-800 hover:bg-emerald-50 border border-gray-200/70'
                    }`}
                  >
                    <span className="truncate flex items-center gap-1.5">
                      <Store size={12} className={active ? 'text-[#FFD60A] shrink-0' : 'text-[#00AF57] shrink-0'} />
                      <span className="truncate">{b.name}</span>
                    </span>
                    {u > 0 && (
                      <span className="px-1.5 py-0.5 rounded-full bg-red-600 text-white text-[10px] font-bold shrink-0">
                        {u}
                      </span>
                    )}
                  </button>
                )
              })}
            </div>

            {/* Hilo de mensajes */}
            <div className="flex-1 flex flex-col min-w-0">
              <div className="px-3 py-2 border-b border-gray-100 bg-white text-xs font-bold text-[#00AF57] truncate">
                {selectedBiz ? selectedBiz.name : 'Selecciona un negocio'}
              </div>
              <div className="flex-1 p-3 space-y-2 overflow-y-auto bg-[#F6FAF7]">
                {threadMsgs.length === 0 ? (
                  <p className="text-xs text-gray-500 text-center py-10">
                    Sin mensajes aún con este local. Escribe abajo para iniciar.
                  </p>
                ) : (
                  threadMsgs.map(m => {
                    const isMine = m.autor === 'admin'
                    return (
                      <div key={m.id} className={`flex ${isMine ? 'justify-end' : 'justify-start'}`}>
                        <div
                          className={`max-w-[85%] px-3 py-2 rounded-2xl text-xs shadow-xs ${
                            isMine
                              ? 'bg-[#00AF57] text-white rounded-br-sm'
                              : 'bg-white text-gray-900 border border-gray-200 rounded-bl-sm'
                          }`}
                        >
                          <p className={`text-[10px] font-bold mb-0.5 ${isMine ? 'text-[#FFD60A]' : 'text-[#00AF57]'}`}>
                            {isMine ? 'Tú (Admin)' : selectedBiz?.name ?? 'Local'}
                          </p>
                          <p className="whitespace-pre-line">{m.contenido}</p>
                          <p className={`text-[9.5px] mt-1 text-right ${isMine ? 'text-white/70' : 'text-gray-400'}`}>
                            {new Date(m.creado_en).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                          </p>
                        </div>
                      </div>
                    )
                  })
                )}
                <div ref={endRef} />
              </div>
              <form onSubmit={handleSend} className="p-2.5 bg-white border-t border-gray-200 flex items-center gap-2">
                <input
                  value={input}
                  onChange={e => setInput(e.target.value)}
                  placeholder={selectedBiz ? `Escribir a ${selectedBiz.name}...` : 'Selecciona un negocio...'}
                  disabled={!selectedId}
                  className="flex-1 text-xs px-3 py-2 rounded-xl border border-gray-300 focus:outline-none focus:border-[#00AF57]"
                />
                <button
                  type="submit"
                  disabled={sending || !input.trim() || !selectedId}
                  aria-label="Enviar mensaje"
                  className="p-2.5 rounded-xl bg-[#00AF57] text-[#FFD60A] disabled:opacity-40 hover:bg-[#008A44] transition"
                >
                  <Send size={15} />
                </button>
              </form>
            </div>
          </div>
        </div>
      )}
    </>
  )
}
