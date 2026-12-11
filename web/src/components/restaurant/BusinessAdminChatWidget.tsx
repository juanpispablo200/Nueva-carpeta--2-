import { useEffect, useRef, useState } from 'react'
import { Headphones, Send, X } from 'lucide-react'
import { supabase } from '../../lib/supabase'

interface AdminBizMsg {
  id: string
  restaurant_id: string
  autor: 'admin' | 'restaurant'
  contenido: string
  leido: boolean
  creado_en: string
}

export default function BusinessAdminChatWidget({
  restaurantId,
  restaurantName,
  offsetAbovePharmacyFab = false,
  variant = 'sidebar',
}: {
  restaurantId: string
  restaurantName: string
  offsetAbovePharmacyFab?: boolean
  variant?: 'sidebar' | 'floating'
}) {
  const [open, setOpen] = useState(false)
  const [msgs, setMsgs] = useState<AdminBizMsg[]>([])
  const [input, setInput] = useState('')
  const [sending, setSending] = useState(false)
  const endRef = useRef<HTMLDivElement>(null)

  const unreadCount = msgs.filter(m => m.autor === 'admin' && !m.leido).length

  async function loadMsgs() {
    const { data } = await supabase
      .from('mensajes_admin_negocio')
      .select('*')
      .eq('restaurant_id', restaurantId)
      .order('creado_en', { ascending: true })
      .limit(100)
    setMsgs((data as AdminBizMsg[]) || [])
  }

  async function markAdminMsgsRead() {
    await supabase
      .from('mensajes_admin_negocio')
      .update({ leido: true })
      .eq('restaurant_id', restaurantId)
      .eq('autor', 'admin')
      .eq('leido', false)
  }

  useEffect(() => {
    loadMsgs()
    const ch = supabase
      .channel(`biz-admin-chat-${restaurantId}`)
      .on(
        'postgres_changes',
        { event: '*', schema: 'public', table: 'mensajes_admin_negocio', filter: `restaurant_id=eq.${restaurantId}` },
        () => { loadMsgs() }
      )
      .subscribe()
    const poll = setInterval(() => { loadMsgs() }, 6000)
    return () => {
      clearInterval(poll)
      supabase.removeChannel(ch)
    }
  }, [restaurantId])

  useEffect(() => {
    if (open) {
      if (unreadCount > 0) {
        markAdminMsgsRead().then(() => loadMsgs())
      }
      setTimeout(() => endRef.current?.scrollIntoView({ behavior: 'smooth' }), 60)
    }
  }, [open, msgs.length])

  async function handleSend(e: React.FormEvent) {
    e.preventDefault()
    const text = input.trim()
    if (!text || sending) return
    setSending(true)
    const { error } = await supabase.from('mensajes_admin_negocio').insert({
      restaurant_id: restaurantId,
      autor: 'restaurant',
      contenido: text,
      leido: false,
    })
    setSending(false)
    if (!error) {
      setInput('')
      await loadMsgs()
    }
  }

  const posClass = offsetAbovePharmacyFab ? 'bottom-20 right-5' : 'bottom-5 right-5'
  const panelPosClass =
    variant === 'sidebar'
      ? 'fixed bottom-4 left-4 md:left-[calc(var(--sidebar-w)+16px)] z-50'
      : 'fixed bottom-5 right-5 z-50'

  return (
    <>
      {variant === 'sidebar' ? (
        <button
          type="button"
          onClick={() => setOpen(o => !o)}
          aria-label="Abrir chat con Administrador Jagoo"
          aria-expanded={open}
          className="w-full flex items-center gap-2.5 px-3 py-2.5 rounded-xl bg-[#FFD600] text-[#006B35] shadow-sm hover:brightness-95 transition font-bold text-sm"
        >
          <Headphones size={17} className="shrink-0" />
          <span className="flex-1 text-left truncate">Soporte Admin</span>
          {unreadCount > 0 && (
            <span className="px-2 py-0.5 rounded-full bg-red-600 text-white text-xs font-extrabold">
              {unreadCount}
            </span>
          )}
        </button>
      ) : (
        !open && (
          <button
            type="button"
            onClick={() => setOpen(true)}
            aria-label="Abrir chat con Administrador Jagoo"
            className={`fixed ${posClass} z-40 flex items-center gap-2 px-4 py-3 rounded-full bg-[#FFD60A] text-[#00AF57] shadow-xl border border-[#00AF57]/20 hover:brightness-95 transition font-bold text-sm`}
          >
            <Headphones size={18} />
            <span>Soporte Admin</span>
            {unreadCount > 0 && (
              <span className="ml-0.5 px-2 py-0.5 rounded-full bg-red-600 text-white text-xs font-extrabold">
                {unreadCount}
              </span>
            )}
          </button>
        )
      )}

      {/* Ventana de chat con Administrador (anclada al costado del sidebar para no tapar botones de pedidos) */}
      {open && (
        <div
          role="dialog"
          aria-modal="false"
          aria-label="Soporte Administrador"
          className={`${panelPosClass} w-[340px] max-w-[calc(100vw-2rem)] bg-white text-gray-900 rounded-2xl shadow-2xl border border-[#DCE8E0] overflow-hidden flex flex-col`}
        >
          <div className="bg-[#00AF57] text-white px-4 py-3 flex items-center justify-between">
            <div className="flex items-center gap-2 min-w-0">
              <div className="w-8 h-8 rounded-full bg-[#FFD60A] text-[#00AF57] flex items-center justify-center shrink-0">
                <Headphones size={16} />
              </div>
              <div className="min-w-0">
                <p className="text-sm font-bold leading-tight truncate">Soporte Administrador</p>
                <p className="text-[11px] text-white/80 truncate">{restaurantName}</p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => setOpen(false)}
              aria-label="Cerrar chat con Administrador"
              className="p-1.5 rounded-lg hover:bg-white/15 transition"
            >
              <X size={16} />
            </button>
          </div>

          <div className="p-3 space-y-2 h-72 overflow-y-auto bg-[#F6FAF7]">
            {msgs.length === 0 ? (
              <p className="text-xs text-gray-500 text-center py-10">
                Escribe aquí para comunicarte directamente con el administrador de Jagoo.
              </p>
            ) : (
              msgs.map(m => {
                const isMine = m.autor === 'restaurant'
                return (
                  <div key={m.id} className={`flex ${isMine ? 'justify-end' : 'justify-start'}`}>
                    <div
                      className={`max-w-[82%] px-3 py-2 rounded-2xl text-xs shadow-xs ${
                        isMine
                          ? 'bg-[#00AF57] text-white rounded-br-sm'
                          : 'bg-white text-gray-900 border border-gray-200 rounded-bl-sm'
                      }`}
                    >
                      <p className={`text-[10px] font-bold mb-0.5 ${isMine ? 'text-[#FFD60A]' : 'text-[#00AF57]'}`}>
                        {isMine ? 'Tu local' : 'Administrador Jagoo'}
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
              placeholder="Escribe un mensaje al admin..."
              className="flex-1 text-xs px-3 py-2 rounded-xl border border-gray-300 focus:outline-none focus:border-[#00AF57]"
            />
            <button
              type="submit"
              disabled={sending || !input.trim()}
              aria-label="Enviar mensaje"
              className="p-2.5 rounded-xl bg-[#00AF57] text-[#FFD60A] disabled:opacity-40 hover:bg-[#008A44] transition"
            >
              <Send size={15} />
            </button>
          </form>
        </div>
      )}
    </>
  )
}
