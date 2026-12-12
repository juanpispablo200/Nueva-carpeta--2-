import { useEffect, useState } from 'react'
import { KeyRound, Lock, Delete, CheckCircle2, X, ShieldAlert } from 'lucide-react'
import type { Order, PinVerificationResult } from '../../lib/types'
import { MAX_PIN_ATTEMPTS, sanitizePinInput } from '../../utils/pinRules'

interface Props {
  order: Order
  onVerify: (orderId: string, pin: string) => Promise<PinVerificationResult>
  onClose: () => void
  onVerifiedSuccess: (orderId: string) => void
}

export default function PickupPinModal({ order, onVerify, onClose, onVerifiedSuccess }: Props) {
  const [pin, setPin] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [attemptsLeft, setAttemptsLeft] = useState<number>(MAX_PIN_ATTEMPTS)
  const [locked, setLocked] = useState(Boolean(order.pickup_pin_locked))

  useEffect(() => {
    setLocked(Boolean(order.pickup_pin_locked))
  }, [order.pickup_pin_locked])

  function appendDigit(digit: string) {
    if (submitting || locked) return
    setError(null)
    setPin(prev => (prev.length < 4 ? prev + digit : prev))
  }

  function backspace() {
    if (submitting || locked) return
    setError(null)
    setPin(prev => prev.slice(0, -1))
  }

  async function handleSubmit(e?: React.FormEvent) {
    e?.preventDefault()
    if (submitting || locked) return
    const clean = sanitizePinInput(pin)
    if (clean.length !== 4) {
      setError('Ingresa los 4 dígitos del PIN del repartidor.')
      return
    }
    setSubmitting(true)
    setError(null)
    const res = await onVerify(order.id, clean)
    setSubmitting(false)
    if (res.ok) {
      onVerifiedSuccess(order.id)
    } else {
      setPin('')
      if (typeof res.attempts_left === 'number') setAttemptsLeft(res.attempts_left)
      if (res.locked) setLocked(true)
      setError(res.error || 'PIN incorrecto. Verifica con el repartidor.')
    }
  }

  const digits = [0, 1, 2, 3].map(idx => pin[idx] ?? '')

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="pickup-pin-title"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 backdrop-blur-sm p-4"
    >
      <div className="w-full max-w-md bg-white rounded-2xl shadow-2xl overflow-hidden">
        {/* Cabecera oscura de alto contraste */}
        <div className="bg-gradient-to-r from-[#0F1A14] to-[#0D2619] px-5 py-4 flex items-center justify-between text-white">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-full bg-[#00B05A]/20 flex items-center justify-center">
              <KeyRound size={20} className="text-[#FFD600]" />
            </div>
            <div>
              <h3 id="pickup-pin-title" className="font-display font-bold text-base">
                Ingresa el PIN del repartidor
              </h3>
              <p className="text-xs text-white/75">
                Pedido #{order.id.slice(0, 6).toUpperCase()} · validación de recogida
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Cerrar"
            className="w-8 h-8 rounded-full bg-white/10 hover:bg-white/20 flex items-center justify-center transition"
          >
            <X size={16} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-5 space-y-4">
          <p className="text-xs text-[#3F4A44] leading-relaxed">
            Pídele al repartidor su código de <strong>4 dígitos</strong> antes de entregarle el pedido. Solo tras validarlo pasará a <strong>Recogido</strong>.
          </p>

          {/* 4 cajas de dígitos + input accesible oculto/sincronizado */}
          <div className="flex justify-center gap-3 py-1">
            {digits.map((d, i) => (
              <div
                key={i}
                className={`w-14 h-16 rounded-2xl flex items-center justify-center font-display text-2xl font-extrabold transition shadow-[0_2px_12px_rgba(0,0,0,0.06)] ${
                  d
                    ? 'bg-[#0F1A14] text-white'
                    : 'bg-[#F7F7F5] text-[#525D57] border border-[#E5E5E0]'
                }`}
              >
                {d || '•'}
              </div>
            ))}
          </div>

          <input
            type="text"
            inputMode="numeric"
            maxLength={4}
            value={pin}
            disabled={locked || submitting}
            onChange={e => {
              setError(null)
              setPin(sanitizePinInput(e.target.value))
            }}
            placeholder="O escribe aquí los 4 dígitos"
            aria-label="PIN de 4 dígitos del repartidor"
            className="w-full text-center tracking-[0.4em] font-bold text-sm bg-[#F7F7F5] border border-[#E5E5E0] rounded-xl py-2.5 text-[#0F1A14] focus:outline-none focus:border-[#00B05A]"
          />

          {locked ? (
            <div className="flex items-start gap-2.5 bg-red-50 border border-red-200 text-red-800 rounded-xl p-3 text-xs font-semibold">
              <Lock size={16} className="shrink-0 mt-0.5" />
              <span>
                Validación bloqueada tras 3 intentos fallidos. Se envió una notificación al administrador.
              </span>
            </div>
          ) : error ? (
            <div role="alert" className="flex items-start gap-2.5 bg-red-50 border border-red-200 text-red-800 rounded-xl p-3 text-xs font-semibold">
              <ShieldAlert size={16} className="shrink-0 mt-0.5" />
              <span>{error}</span>
            </div>
          ) : (
            <p className="text-center text-[11px] font-semibold text-[#525D57]">
              Intentos disponibles: {attemptsLeft} de {MAX_PIN_ATTEMPTS}
            </p>
          )}

          {/* Teclado numérico táctil */}
          <div className="grid grid-cols-3 gap-2">
            {['1', '2', '3', '4', '5', '6', '7', '8', '9'].map(n => (
              <button
                key={n}
                type="button"
                disabled={locked || submitting}
                onClick={() => appendDigit(n)}
                className="h-12 rounded-xl bg-[#F7F7F5] hover:bg-[#EAEAE6] active:scale-95 text-[#0F1A14] font-display font-bold text-lg transition disabled:opacity-40"
              >
                {n}
              </button>
            ))}
            <button
              type="button"
              disabled={locked || submitting}
              onClick={() => {
                setPin('')
                setError(null)
              }}
              className="h-12 rounded-xl bg-[#F7F7F5] hover:bg-[#EAEAE6] text-[#3F4A44] font-bold text-xs transition disabled:opacity-40"
            >
              Limpiar
            </button>
            <button
              type="button"
              disabled={locked || submitting}
              onClick={() => appendDigit('0')}
              className="h-12 rounded-xl bg-[#F7F7F5] hover:bg-[#EAEAE6] active:scale-95 text-[#0F1A14] font-display font-bold text-lg transition disabled:opacity-40"
            >
              0
            </button>
            <button
              type="button"
              disabled={locked || submitting}
              onClick={backspace}
              aria-label="Borrar último dígito"
              className="h-12 rounded-xl bg-[#F7F7F5] hover:bg-[#EAEAE6] text-[#0F1A14] flex items-center justify-center transition disabled:opacity-40"
            >
              <Delete size={18} />
            </button>
          </div>

          <div className="flex gap-2.5 pt-1">
            <button
              type="button"
              onClick={onClose}
              className="flex-1 py-3 rounded-2xl bg-[#F7F7F5] hover:bg-[#EAEAE6] text-[#0F1A14] text-sm font-bold transition"
            >
              Cancelar
            </button>
            <button
              type="submit"
              disabled={locked || submitting || pin.length !== 4}
              className="flex-[1.5] py-3 rounded-2xl bg-[#FFD600] hover:brightness-95 disabled:opacity-45 text-[#0F1A14] text-sm font-extrabold inline-flex items-center justify-center gap-2 transition shadow-sm"
            >
              <CheckCircle2 size={16} />
              {submitting ? 'Validando…' : 'Validar PIN y entregar'}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}
