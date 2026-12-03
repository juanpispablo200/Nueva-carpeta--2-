import { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  Mail, Lock, Eye, EyeOff, AlertCircle, ArrowLeft, ArrowRight, Package,
  Activity, Users, CreditCard, Check
} from 'lucide-react'
import { supabase, getMyProfile } from '../lib/supabase'
import { ROLE_HOME } from '../lib/nav'

const LIVE_ORDERS = [
  { id: '#1042', store: 'Brasa & Pan', status: 'En camino', eta: '6 min' },
  { id: '#1043', store: 'Licorería El Roble', status: 'Preparando', eta: '11 min' },
  { id: '#1044', store: 'Farmacia Salud Total', status: 'En camino', eta: '4 min' },
] as const

function useCountUp(target: number, durationMs = 1100): number {
  const [value, setValue] = useState(0)

  useEffect(() => {
    const prefersReduced =
      typeof window !== 'undefined' &&
      window.matchMedia('(prefers-reduced-motion: reduce)').matches
    if (prefersReduced) {
      setValue(target)
      return
    }

    let frameId = 0
    const start = performance.now()
    const tick = (now: number) => {
      const progress = Math.min(1, (now - start) / durationMs)
      const eased = 1 - Math.pow(1 - progress, 3)
      setValue(Math.round(eased * target))
      if (progress < 1) frameId = requestAnimationFrame(tick)
    }
    frameId = requestAnimationFrame(tick)
    return () => cancelAnimationFrame(frameId)
  }, [target, durationMs])

  return value
}

export default function LoginPage() {
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPass, setShowPass] = useState(false)
  const [rememberMe, setRememberMe] = useState(true)
  const [error, setError] = useState('')
  const [shakeKey, setShakeKey] = useState(0)
  const [loading, setLoading] = useState(false)
  const [mode, setMode] = useState<'login' | 'reset'>('login')
  const [resetSent, setResetSent] = useState(false)
  const [activeOrderIdx, setActiveOrderIdx] = useState(0)

  const ordersToday = useCountUp(148, 1200)
  const activeDrivers = useCountUp(19, 1000)

  useEffect(() => {
    const authError = sessionStorage.getItem('authError')
    if (authError) {
      setError(authError)
      sessionStorage.removeItem('authError')
    }
  }, [])

  // Rotar tarjetas de "pedidos en vivo" cada 4 segundos
  useEffect(() => {
    const prefersReduced =
      typeof window !== 'undefined' &&
      window.matchMedia('(prefers-reduced-motion: reduce)').matches
    if (prefersReduced) return

    const timer = window.setInterval(() => {
      setActiveOrderIdx(i => (i + 1) % LIVE_ORDERS.length)
    }, 5000)
    return () => window.clearInterval(timer)
  }, [])

  async function handleLogin(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      const { error: authError } = await supabase.auth.signInWithPassword({ email, password })
      if (authError) throw new Error(authError.message)

      const profile = await getMyProfile()
      if (!profile) throw new Error('No se encontró el perfil de usuario')
      if (!profile.is_active) {
        await supabase.auth.signOut()
        throw new Error('Tu cuenta ha sido desactivada. Contacta al administrador.')
      }

      const returnUrl = sessionStorage.getItem('returnUrl')
      sessionStorage.removeItem('returnUrl')
      navigate(returnUrl || ROLE_HOME[profile.role], { replace: true })
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Error desconocido'
      if (msg.toLowerCase().includes('invalid login')) setError('Correo o contraseña incorrectos')
      else if (msg.toLowerCase().includes('network')) setError('Sin conexión. Verifica tu internet')
      else setError(msg)
      setShakeKey(k => k + 1)
    } finally {
      setLoading(false)
    }
  }

  async function handleResetPassword(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      const { error } = await supabase.auth.resetPasswordForEmail(email, {
        redirectTo: `${window.location.origin}/reset-password`,
      })
      if (error) throw error
      setResetSent(true)
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Error al enviar el correo')
      setShakeKey(k => k + 1)
    } finally {
      setLoading(false)
    }
  }

  const currentLiveOrder = LIVE_ORDERS[activeOrderIdx]

  return (
    <div className="min-h-screen flex items-stretch bg-[#F3F6F4] font-sans relative overflow-hidden">
      {/* Atmósfera relajada a pantalla completa (cubre ambas columnas suavemente) */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -inset-24 jagoo-breathe"
        style={{
          background:
            'radial-gradient(circle at 78% 18%, rgba(255,214,10,0.14), transparent 44%), radial-gradient(circle at 64% 84%, rgba(11,66,34,0.10), transparent 48%)',
        }}
      />
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -top-28 right-[-80px] w-[420px] h-[420px] rounded-full bg-[#0B4222]/[0.05] blur-2xl jagoo-float-a"
      />
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -bottom-32 right-[12%] w-[380px] h-[380px] rounded-full bg-[#FFD60A]/[0.11] blur-3xl jagoo-float-c"
      />
      <div
        aria-hidden="true"
        className="pointer-events-none absolute top-[42%] left-[44%] w-[260px] h-[260px] rounded-full bg-[#0B4222]/[0.04] blur-2xl jagoo-float-b"
      />
      {/* Líneas de mapa muy sutiles en toda la zona derecha */}
      <svg
        aria-hidden="true"
        viewBox="0 0 800 800"
        preserveAspectRatio="xMidYMid slice"
        className="pointer-events-none hidden lg:block absolute inset-y-0 right-0 w-[56%] h-full opacity-60"
      >
        <g stroke="rgba(11,66,34,0.045)" strokeWidth="1" fill="none">
          <line x1="0" y1="140" x2="800" y2="140" />
          <line x1="0" y1="320" x2="800" y2="320" />
          <line x1="0" y1="520" x2="800" y2="520" />
          <line x1="0" y1="680" x2="800" y2="680" />
          <line x1="160" y1="0" x2="160" y2="800" />
          <line x1="400" y1="0" x2="400" y2="800" />
          <line x1="640" y1="0" x2="640" y2="800" />
        </g>
        <path
          d="M -20 620 C 160 560, 260 360, 460 380 C 620 396, 680 220, 820 180"
          fill="none"
          stroke="rgba(11,66,34,0.09)"
          strokeWidth="2"
          strokeLinecap="round"
          className="jagoo-route-draw"
        />
      </svg>

      {/* Columna izquierda – verde corporativo animado (solo desktop) */}
      <div className="hidden lg:flex flex-col justify-between w-[46%] max-w-[600px] shrink-0 bg-[#0B4222] px-11 py-10 relative overflow-hidden z-10">
        {/* Degradado que respira suavemente */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -inset-16 jagoo-breathe"
          style={{
            background:
              'radial-gradient(circle at 22% 24%, rgba(255,214,10,0.16), transparent 48%), radial-gradient(circle at 82% 76%, rgba(34,197,94,0.22), transparent 52%)',
          }}
        />

        {/* Círculos translúcidos flotantes */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -top-24 -right-24 w-[360px] h-[360px] rounded-full border-[40px] border-white/[0.04] jagoo-float-a"
        />
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -bottom-28 -left-24 w-[320px] h-[320px] rounded-full bg-white/[0.035] jagoo-float-b"
        />
        <div
          aria-hidden="true"
          className="pointer-events-none absolute top-[44%] right-8 w-24 h-24 rounded-full bg-[#FFD60A]/[0.07] jagoo-float-b"
        />

        {/* Contenido superior */}
        <div className="relative z-10">
          {/* Logo */}
          <div className="flex items-center gap-3.5 mb-10 jagoo-stagger" style={{ animationDelay: '0ms' }}>
            <div className="w-11 h-11 rounded-xl bg-[#FFD60A] flex items-center justify-center shadow-md">
              <Package size={21} color="#0B4222" strokeWidth={2.5} />
            </div>
            <div>
              <span className="font-display font-extrabold text-white text-xl leading-none block">Jagoo</span>
              <span className="text-[11px] text-[#FFD60A]/90 font-bold tracking-[0.12em] uppercase mt-1 block">
                Panel de gestión
              </span>
            </div>
          </div>

          {/* Titular con entrada escalonada + brillo único en "con precisión" */}
          <h2 className="font-display text-[34px] font-extrabold text-white leading-[1.15] mb-3.5">
            <span className="block jagoo-stagger" style={{ animationDelay: '90ms' }}>
              Gestiona tu operación
            </span>
            <span
              className="relative inline-block overflow-hidden text-[#FFD60A] jagoo-stagger"
              style={{ animationDelay: '200ms' }}
            >
              con precisión
              <span
                aria-hidden="true"
                className="pointer-events-none absolute inset-y-0 left-0 w-1/2 jagoo-shimmer-bar"
                style={{
                  background:
                    'linear-gradient(90deg, transparent, rgba(255,255,255,0.65), transparent)',
                }}
              />
            </span>
          </h2>

          <p
            className="text-white/75 text-[14.5px] leading-relaxed max-w-[400px] mb-6 jagoo-stagger"
            style={{ animationDelay: '280ms' }}
          >
            Monitorea pedidos en tiempo real, administra repartidores, restaurantes y pagos desde un solo lugar.
          </p>

          {/* Mini mapa estilizado + ruta punteada amarilla + moto en loop */}
          <div
            className="relative rounded-2xl bg-[#08341A]/80 border border-white/10 p-4 mb-5 overflow-hidden jagoo-stagger"
            style={{ animationDelay: '340ms' }}
          >
            <svg
              viewBox="0 0 380 128"
              className="w-full h-[116px] block"
              aria-hidden="true"
            >
              {/* Calles sutiles */}
              <g stroke="rgba(255,255,255,0.08)" strokeWidth="1.2" fill="none">
                <line x1="0" y1="28" x2="380" y2="28" />
                <line x1="0" y1="68" x2="380" y2="68" />
                <line x1="0" y1="104" x2="380" y2="104" />
                <line x1="58" y1="0" x2="58" y2="128" />
                <line x1="142" y1="0" x2="142" y2="128" />
                <line x1="234" y1="0" x2="234" y2="128" />
                <line x1="318" y1="0" x2="318" y2="128" />
              </g>

              {/* Manzanas suaves */}
              <rect x="66" y="34" width="68" height="28" rx="6" fill="rgba(255,255,255,0.035)" />
              <rect x="150" y="74" width="76" height="24" rx="6" fill="rgba(255,255,255,0.035)" />
              <rect x="242" y="34" width="68" height="28" rx="6" fill="rgba(255,255,255,0.035)" />

              {/* Puntos origen (comercio) y destino (cliente) */}
              <circle cx="34" cy="94" r="6" fill="#FFD60A" fillOpacity="0.25" />
              <circle cx="34" cy="94" r="3.5" fill="#FFD60A" />
              <circle cx="346" cy="34" r="7" fill="#22C55E" fillOpacity="0.28" />
              <circle cx="346" cy="34" r="3.8" fill="#22C55E" />

              {/* Ruta punteada amarilla que se dibuja sola */}
              <path
                id="jagoo-login-route"
                d="M 34 94 C 82 94, 96 42, 162 48 C 228 54, 240 94, 294 74 C 324 62, 330 34, 346 34"
                fill="none"
                stroke="#FFD60A"
                strokeWidth="2.5"
                strokeLinecap="round"
                className="jagoo-route-draw"
              />

              {/* Moto recorriendo la ruta en loop */}
              <g>
                <circle r="10" fill="#FFD60A" />
                <path
                  d="M-4.5 2.5h2.2l1.6-3.2h2.6l1.3 3.2h1.6M-3.2 2.5a1.6 1.6 0 1 0 0 .1M3.2 2.5a1.6 1.6 0 1 0 0 .1"
                  fill="none"
                  stroke="#0B4222"
                  strokeWidth="1.4"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                />
                <animateMotion dur="12s" repeatCount="indefinite" rotate="auto">
                  <mpath href="#jagoo-login-route" />
                </animateMotion>
              </g>
            </svg>

            {/* Tarjeta flotante rotativa de "pedidos en vivo" */}
            <div className="mt-2 min-h-[44px] flex items-center">
              <div
                key={currentLiveOrder.id}
                className="w-full flex items-center justify-between gap-3 rounded-xl bg-white/[0.08] border border-white/10 px-3.5 py-2 jagoo-live-card"
              >
                <div className="flex items-center gap-2.5 min-w-0">
                  <span className="relative flex h-2.5 w-2.5 shrink-0">
                    <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald-400 opacity-75" />
                    <span className="relative inline-flex rounded-full h-2.5 w-2.5 bg-emerald-400" />
                  </span>
                  <span className="text-xs font-semibold text-white truncate">
                    {currentLiveOrder.id} · {currentLiveOrder.store} ·{' '}
                    <span className="text-[#FFD60A]">{currentLiveOrder.status}</span>
                  </span>
                </div>
                <span className="text-[11px] font-bold text-emerald-200/90 shrink-0">
                  {currentLiveOrder.eta}
                </span>
              </div>
            </div>
          </div>

          {/* Contadores animados (count-up) */}
          <div
            className="grid grid-cols-2 gap-3 mb-6 jagoo-stagger"
            style={{ animationDelay: '420ms' }}
          >
            <div className="rounded-xl bg-white/[0.06] border border-white/10 px-4 py-3">
              <p className="font-display text-2xl font-extrabold text-[#FFD60A] leading-none tabular-nums">
                {ordersToday}
              </p>
              <p className="text-xs text-white/75 font-medium mt-1">Pedidos hoy</p>
            </div>
            <div className="rounded-xl bg-white/[0.06] border border-white/10 px-4 py-3">
              <p className="font-display text-2xl font-extrabold text-white leading-none tabular-nums">
                {activeDrivers}
              </p>
              <p className="text-xs text-white/75 font-medium mt-1">Repartidores activos</p>
            </div>
          </div>

          {/* 3 pilares clave (preservados) */}
          <div className="space-y-2.5 jagoo-stagger" style={{ animationDelay: '480ms' }}>
            <div className="flex items-center gap-3">
              <div className="w-8 h-8 rounded-lg bg-[#FFD60A]/15 border border-[#FFD60A]/20 flex items-center justify-center shrink-0">
                <Activity size={15} className="text-[#FFD60A]" />
              </div>
              <span className="text-sm font-medium text-white/90">Pedidos en vivo</span>
            </div>
            <div className="flex items-center gap-3">
              <div className="w-8 h-8 rounded-lg bg-[#FFD60A]/15 border border-[#FFD60A]/20 flex items-center justify-center shrink-0">
                <Users size={15} className="text-[#FFD60A]" />
              </div>
              <span className="text-sm font-medium text-white/90">Repartidores y restaurantes</span>
            </div>
            <div className="flex items-center gap-3">
              <div className="w-8 h-8 rounded-lg bg-[#FFD60A]/15 border border-[#FFD60A]/20 flex items-center justify-center shrink-0">
                <CreditCard size={15} className="text-[#FFD60A]" />
              </div>
              <span className="text-sm font-medium text-white/90">Pagos y reportes</span>
            </div>
          </div>
        </div>

        {/* Footer */}
        <div className="relative z-10 border-t border-white/10 pt-4 mt-6">
          <p className="text-xs text-white/60 font-medium">© 2026 Jagoo · Todos los derechos reservados</p>
        </div>
      </div>

      {/* Columna derecha – tarjeta blanca traslúcida sobre atmósfera relajada */}
      <div className="relative z-10 flex-1 flex flex-col items-center justify-center px-5 py-10">
        {/* Logo compacto solo en móvil */}
        <div className="lg:hidden flex items-center gap-3 mb-7 jagoo-stagger">
          <div className="w-10 h-10 rounded-xl bg-[#0B4222] flex items-center justify-center shadow-sm">
            <Package size={19} color="#FFD60A" strokeWidth={2.5} />
          </div>
          <div>
            <span className="font-display font-extrabold text-[#0B4222] text-lg leading-none block">Jagoo</span>
            <span className="text-[10px] text-neutral-600 font-bold tracking-wider uppercase">Panel de gestión</span>
          </div>
        </div>

        <div
          key={shakeKey > 0 ? `shake-${shakeKey}` : 'card-initial'}
          className={`w-full max-w-[420px] bg-white/95 backdrop-blur-md rounded-2xl shadow-[0_18px_48px_rgba(11,66,34,0.11)] border border-white/80 overflow-hidden ${
            shakeKey > 0 ? 'jagoo-shake' : 'jagoo-card-enter'
          }`}
        >
          {/* Barra superior amarilla */}
          <div className="h-1.5 w-full bg-[#FFD60A]" />

          <div className="p-8 sm:p-9">
            {resetSent ? (
              <div className="text-center space-y-5 jagoo-stagger">
                <div className="w-16 h-16 mx-auto rounded-full bg-emerald-100 flex items-center justify-center">
                  <Mail size={28} className="text-[#0B4222]" />
                </div>
                <div>
                  <h2 className="font-display text-2xl font-bold text-neutral-900 mb-2">Revisa tu correo</h2>
                  <p className="text-sm text-neutral-600">
                    Te enviamos un enlace a <strong>{email}</strong> para restablecer tu contraseña.
                  </p>
                </div>
                <button
                  onClick={() => { setMode('login'); setResetSent(false) }}
                  className="w-full py-3 rounded-xl bg-[#0B4222] hover:bg-[#08341A] text-white font-bold text-sm transition-all hover:-translate-y-0.5 hover:shadow-md"
                >
                  Volver al inicio de sesión
                </button>
              </div>
            ) : mode === 'login' ? (
              <>
                <div className="mb-7 jagoo-stagger" style={{ animationDelay: '0ms' }}>
                  <h1 className="font-display text-[26px] font-extrabold text-neutral-900 leading-tight mb-1">
                    Bienvenido
                  </h1>
                  <p className="text-sm text-neutral-600">Ingresa tus credenciales para continuar.</p>
                </div>

                <form onSubmit={handleLogin} className="space-y-4">
                  <div className="jagoo-stagger" style={{ animationDelay: '80ms' }}>
                    <label htmlFor="login-email" className="block text-xs font-semibold text-neutral-700 mb-1.5">
                      Correo electrónico
                    </label>
                    <input
                      id="login-email"
                      type="email"
                      required
                      value={email}
                      onChange={e => setEmail(e.target.value)}
                      placeholder="nombre@empresa.com"
                      autoComplete="email"
                      className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-neutral-300 bg-white text-neutral-900 placeholder:text-neutral-500 focus:outline-none focus:border-[#0B4222] focus:shadow-[0_0_0_4px_rgba(11,66,34,0.12)] transition-all"
                    />
                  </div>

                  <div className="jagoo-stagger" style={{ animationDelay: '160ms' }}>
                    <div className="flex items-center justify-between mb-1.5">
                      <label htmlFor="login-password" className="block text-xs font-semibold text-neutral-700">
                        Contraseña
                      </label>
                      <button
                        type="button"
                        onClick={() => setMode('reset')}
                        className="text-xs text-[#0B4222] hover:underline font-semibold"
                      >
                        ¿Olvidaste tu contraseña?
                      </button>
                    </div>
                    <div className="relative">
                      <input
                        id="login-password"
                        type={showPass ? 'text' : 'password'}
                        required
                        value={password}
                        onChange={e => setPassword(e.target.value)}
                        placeholder="Tu contraseña"
                        autoComplete="current-password"
                        className="w-full px-3.5 pr-10 py-2.5 text-sm rounded-xl border border-neutral-300 bg-white text-neutral-900 placeholder:text-neutral-500 focus:outline-none focus:border-[#0B4222] focus:shadow-[0_0_0_4px_rgba(11,66,34,0.12)] transition-all"
                      />
                      <button
                        type="button"
                        aria-label={showPass ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                        onClick={() => setShowPass(!showPass)}
                        className="absolute right-3 top-1/2 -translate-y-1/2 text-neutral-500 hover:text-neutral-800 transition-colors"
                      >
                        {showPass ? <EyeOff size={16} /> : <Eye size={16} />}
                      </button>
                    </div>
                  </div>

                  {/* Mantener sesión iniciada */}
                  <label
                    className="flex items-center gap-2.5 cursor-pointer select-none pt-1 jagoo-stagger"
                    style={{ animationDelay: '240ms' }}
                  >
                    <button
                      type="button"
                      role="checkbox"
                      aria-checked={rememberMe}
                      onClick={() => setRememberMe(!rememberMe)}
                      className={`w-4 h-4 rounded flex items-center justify-center border transition-colors ${
                        rememberMe
                          ? 'bg-[#0B4222] border-[#0B4222] text-white'
                          : 'bg-white border-neutral-300'
                      }`}
                    >
                      {rememberMe && <Check size={11} strokeWidth={3} />}
                    </button>
                    <span className="text-xs text-neutral-700 font-medium">Mantener sesión iniciada</span>
                  </label>

                  {error && (
                    <div className="flex items-start gap-2.5 p-3 rounded-xl bg-red-50 border border-red-100">
                      <AlertCircle size={15} className="text-red-600 mt-0.5 shrink-0" />
                      <p className="text-xs font-medium text-red-700">{error}</p>
                    </div>
                  )}

                  <div className="jagoo-stagger pt-1" style={{ animationDelay: '320ms' }}>
                    <button
                      type="submit"
                      disabled={loading}
                      className="group w-full py-3 rounded-xl bg-[#0B4222] hover:bg-[#08341A] disabled:opacity-60 text-white text-sm font-bold shadow-sm hover:-translate-y-0.5 hover:shadow-[0_10px_24px_rgba(11,66,34,0.22)] active:translate-y-0 transition-all flex items-center justify-center gap-2"
                    >
                      {loading ? (
                        <>
                          <svg className="animate-spin w-4 h-4" viewBox="0 0 24 24" fill="none">
                            <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                            <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8v8z" />
                          </svg>
                          <span>Verificando...</span>
                        </>
                      ) : (
                        <>
                          <span>Ingresar al panel</span>
                          <ArrowRight
                            size={16}
                            className="transition-transform duration-200 group-hover:translate-x-1"
                          />
                        </>
                      )}
                    </button>
                  </div>
                </form>

                <div
                  className="mt-5 pt-4 border-t border-neutral-100 flex items-center justify-center gap-1.5 text-[11px] text-neutral-500 jagoo-stagger"
                  style={{ animationDelay: '400ms' }}
                >
                  <Lock size={12} />
                  <span>Acceso solo para personal autorizado</span>
                </div>
              </>
            ) : (
              <>
                <button
                  onClick={() => { setMode('login'); setError('') }}
                  className="flex items-center gap-1.5 text-xs font-semibold text-neutral-500 hover:text-neutral-800 mb-6 transition-colors"
                >
                  <ArrowLeft size={15} /> Volver al inicio
                </button>

                <div className="mb-6 jagoo-stagger" style={{ animationDelay: '0ms' }}>
                  <h1 className="font-display text-2xl font-extrabold text-neutral-900 mb-1">Recuperar acceso</h1>
                  <p className="text-sm text-neutral-600">Te enviaremos un enlace a tu correo</p>
                </div>

                <form onSubmit={handleResetPassword} className="space-y-4">
                  <div className="jagoo-stagger" style={{ animationDelay: '80ms' }}>
                    <label htmlFor="reset-email" className="block text-xs font-semibold text-neutral-700 mb-1.5">
                      Correo electrónico
                    </label>
                    <input
                      id="reset-email"
                      type="email"
                      required
                      value={email}
                      onChange={e => setEmail(e.target.value)}
                      placeholder="nombre@empresa.com"
                      autoComplete="email"
                      className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-neutral-300 bg-white text-neutral-900 placeholder:text-neutral-500 focus:outline-none focus:border-[#0B4222] focus:shadow-[0_0_0_4px_rgba(11,66,34,0.12)] transition-all"
                    />
                  </div>

                  {error && (
                    <div className="flex items-start gap-2.5 p-3 rounded-xl bg-red-50 border border-red-100">
                      <AlertCircle size={15} className="text-red-600 mt-0.5 shrink-0" />
                      <p className="text-xs font-medium text-red-700">{error}</p>
                    </div>
                  )}

                  <div className="jagoo-stagger" style={{ animationDelay: '160ms' }}>
                    <button
                      type="submit"
                      disabled={loading}
                      className="group w-full py-3 rounded-xl bg-[#0B4222] hover:bg-[#08341A] disabled:opacity-60 text-white text-sm font-bold shadow-sm hover:-translate-y-0.5 hover:shadow-[0_10px_24px_rgba(11,66,34,0.22)] transition-all flex items-center justify-center gap-2"
                    >
                      <span>{loading ? 'Enviando...' : 'Enviar enlace de recuperación'}</span>
                      {!loading && (
                        <ArrowRight
                          size={16}
                          className="transition-transform duration-200 group-hover:translate-x-1"
                        />
                      )}
                    </button>
                  </div>
                </form>
              </>
            )}
          </div>
        </div>
      </div>
    </div>
  )
}
