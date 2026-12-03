import { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  Mail, Lock, Eye, EyeOff, AlertCircle, ArrowLeft, ArrowRight, Package,
  Activity, Users, CreditCard, Check
} from 'lucide-react'
import { supabase, getMyProfile } from '../lib/supabase'
import { ROLE_HOME } from '../lib/nav'
import LoginCityScene from '../components/auth/LoginCityScene'

const LIVE_TOASTS = [
  { id: '#1042', store: 'Brasa & Pan', status: 'En camino', eta: '6 min', pos: 'top-8 right-7' },
  { id: '#1043', store: 'Licorería El Roble', status: 'Preparando', eta: '11 min', pos: 'top-[42%] right-6' },
  { id: '#1044', store: 'Farmacia Salud Total', status: 'En camino', eta: '4 min', pos: 'bottom-28 right-7' },
  { id: '#1045', store: 'Mini Market La Esquina', status: 'Listo', eta: '2 min', pos: 'top-[22%] right-8' },
] as const

function useReducedMotion(): boolean {
  const [reduced, setReduced] = useState(false)
  useEffect(() => {
    if (typeof window === 'undefined') return
    const mq = window.matchMedia('(prefers-reduced-motion: reduce)')
    setReduced(mq.matches)
    const onChange = (e: MediaQueryListEvent) => setReduced(e.matches)
    mq.addEventListener('change', onChange)
    return () => mq.removeEventListener('change', onChange)
  }, [])
  return reduced
}

function useLiveCounter(
  initialTarget: number,
  durationMs: number,
  incrementEveryMs: number,
  paused: boolean,
  reducedMotion: boolean
): number {
  const [value, setValue] = useState(reducedMotion ? initialTarget : 0)
  const [countUpDone, setCountUpDone] = useState(reducedMotion)

  useEffect(() => {
    if (reducedMotion) {
      setValue(initialTarget)
      setCountUpDone(true)
      return
    }
    let frameId = 0
    const start = performance.now()
    const tick = (now: number) => {
      const progress = Math.min(1, (now - start) / durationMs)
      const eased = 1 - Math.pow(1 - progress, 3)
      setValue(Math.round(eased * initialTarget))
      if (progress < 1) {
        frameId = requestAnimationFrame(tick)
      } else {
        setCountUpDone(true)
      }
    }
    frameId = requestAnimationFrame(tick)
    return () => cancelAnimationFrame(frameId)
  }, [initialTarget, durationMs, reducedMotion])

  // Variación en vivo suave (+1 de vez en cuando)
  useEffect(() => {
    if (!countUpDone || paused || reducedMotion) return
    const timer = window.setInterval(() => {
      setValue(v => v + 1)
    }, incrementEveryMs)
    return () => window.clearInterval(timer)
  }, [countUpDone, paused, reducedMotion, incrementEveryMs])

  return value
}

export default function LoginPage() {
  const navigate = useNavigate()
  const reducedMotion = useReducedMotion()

  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPass, setShowPass] = useState(false)
  const [rememberMe, setRememberMe] = useState(true)
  const [error, setError] = useState('')
  const [shakeKey, setShakeKey] = useState(0)
  const [loading, setLoading] = useState(false)
  const [mode, setMode] = useState<'login' | 'reset'>('login')
  const [resetSent, setResetSent] = useState(false)
  const [toastIdx, setToastIdx] = useState(0)
  const [tabHidden, setTabHidden] = useState(false)
  const [parallax, setParallax] = useState({ x: 0, y: 0 })

  const ordersToday = useLiveCounter(148, 1200, 9500, tabHidden, reducedMotion)
  const activeDrivers = useLiveCounter(19, 1000, 26000, tabHidden, reducedMotion)

  // Pausar animaciones cuando la pestaña no está visible
  useEffect(() => {
    const onVis = () => setTabHidden(document.visibilityState === 'hidden')
    document.addEventListener('visibilitychange', onVis)
    return () => document.removeEventListener('visibilitychange', onVis)
  }, [])

  useEffect(() => {
    const authError = sessionStorage.getItem('authError')
    if (authError) {
      setError(authError)
      sessionStorage.removeItem('authError')
    }
  }, [])

  // Rotar notificaciones flotantes tipo toast cada 3.6 segundos
  useEffect(() => {
    if (tabHidden || reducedMotion) return
    const timer = window.setInterval(() => {
      setToastIdx(i => (i + 1) % LIVE_TOASTS.length)
    }, 3600)
    return () => window.clearInterval(timer)
  }, [tabHidden, reducedMotion])

  function handleMouseMove(e: React.MouseEvent<HTMLDivElement>) {
    if (reducedMotion || tabHidden) return
    const rect = e.currentTarget.getBoundingClientRect()
    const nx = ((e.clientX - rect.left) / rect.width - 0.5) * 2
    const ny = ((e.clientY - rect.top) / rect.height - 0.5) * 2
    setParallax({ x: Math.round(-nx * 10), y: Math.round(-ny * 10) })
  }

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

  const currentToast = LIVE_TOASTS[toastIdx]

  return (
    <div
      className={`min-h-screen flex items-stretch bg-[#F4F7F5] font-sans relative overflow-hidden ${
        tabHidden ? 'jagoo-paused' : ''
      }`}
    >
      {/* En móvil: el mapa urbano se muestra a baja intensidad como fondo detrás del formulario */}
      <div className="lg:hidden absolute inset-0 bg-[#0B4222] pointer-events-none">
        <LoginCityScene
          parallax={{ x: 0, y: 0 }}
          paused={tabHidden}
          reducedMotion={reducedMotion}
          subtle
        />
        <div className="absolute inset-0 bg-[#F4F7F5]/88 backdrop-blur-[2px]" />
      </div>

      {/* Panel izquierdo – escena de ciudad animada de borde a borde (desktop) */}
      <div
        onMouseMove={handleMouseMove}
        onMouseLeave={() => setParallax({ x: 0, y: 0 })}
        className="hidden lg:flex flex-col justify-between w-[48%] max-w-[660px] shrink-0 bg-[#0B4222] px-12 py-11 relative overflow-hidden z-10"
      >
        {/* Escena urbana completa sin marcos ni contenedores */}
        <LoginCityScene
          parallax={parallax}
          paused={tabHidden}
          reducedMotion={reducedMotion}
        />

        {/* Degradado oscuro a la izquierda y abajo para legibilidad impecable */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0"
          style={{
            background:
              'linear-gradient(90deg, rgba(6,34,17,0.92) 0%, rgba(11,66,34,0.70) 56%, rgba(11,66,34,0.18) 100%), linear-gradient(0deg, rgba(6,34,17,0.88) 0%, rgba(11,66,34,0.22) 38%, rgba(11,66,34,0.05) 100%)',
          }}
        />

        {/* Notificación flotante tipo toast rotando por distintas zonas del mapa */}
        <div
          key={currentToast.id}
          className={`pointer-events-none absolute ${currentToast.pos} z-20 jagoo-live-card max-w-[290px]`}
        >
          <div className="flex items-center gap-2.5 rounded-full bg-[#062413]/85 backdrop-blur-md border border-white/15 px-3.5 py-2 shadow-[0_10px_28px_rgba(0,0,0,0.28)]">
            <span className="relative flex h-2.5 w-2.5 shrink-0">
              <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald-400 opacity-75" />
              <span className="relative inline-flex rounded-full h-2.5 w-2.5 bg-emerald-400" />
            </span>
            <span className="text-[11.5px] font-semibold text-white truncate">
              {currentToast.id} · {currentToast.store} ·{' '}
              <span className="text-[#FFD60A]">{currentToast.status}</span> · {currentToast.eta}
            </span>
          </div>
        </div>

        {/* Contenido superior sobre el mapa */}
        <div className="relative z-10">
          {/* Logo */}
          <div className="flex items-center gap-3.5 mb-14 jagoo-stagger" style={{ animationDelay: '0ms' }}>
            <div className="w-11 h-11 rounded-xl bg-[#FFD60A] flex items-center justify-center shadow-lg">
              <Package size={21} color="#0B4222" strokeWidth={2.5} />
            </div>
            <div>
              <span className="font-display font-extrabold text-white text-xl leading-none block">Jagoo</span>
              <span className="text-[11px] text-[#FFD60A]/95 font-bold tracking-[0.12em] uppercase mt-1 block">
                Panel de gestión
              </span>
            </div>
          </div>

          {/* Titular escalonado + brillo único en "con precisión" */}
          <h2 className="font-display text-[38px] font-extrabold text-white leading-[1.12] mb-4 max-w-[420px]">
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
            className="text-white/80 text-[15px] leading-relaxed max-w-[380px] mb-9 jagoo-stagger"
            style={{ animationDelay: '280ms' }}
          >
            Monitorea pedidos en tiempo real, administra repartidores, restaurantes y pagos desde un solo lugar.
          </p>

          {/* Contadores en vivo SIN cajas: tipografía grande directa sobre el fondo */}
          <div
            className="flex items-baseline gap-10 mb-9 jagoo-stagger"
            style={{ animationDelay: '350ms' }}
          >
            <div>
              <p className="font-display text-[42px] font-extrabold text-[#FFD60A] leading-none tabular-nums tracking-tight drop-shadow-sm">
                {ordersToday}
              </p>
              <p className="text-xs text-white/80 font-semibold uppercase tracking-wider mt-1.5">
                Pedidos hoy
              </p>
            </div>
            <div className="h-10 w-px bg-white/15 self-center" aria-hidden="true" />
            <div>
              <p className="font-display text-[42px] font-extrabold text-white leading-none tabular-nums tracking-tight drop-shadow-sm">
                {activeDrivers}
              </p>
              <p className="text-xs text-white/80 font-semibold uppercase tracking-wider mt-1.5">
                Repartidores activos
              </p>
            </div>
          </div>

          {/* 3 pilares clave */}
          <div className="space-y-3.5 jagoo-stagger" style={{ animationDelay: '430ms' }}>
            <div className="flex items-center gap-3.5">
              <div className="w-9 h-9 rounded-lg bg-[#FFD60A]/15 border border-[#FFD60A]/25 backdrop-blur-xs flex items-center justify-center shrink-0">
                <Activity size={16} className="text-[#FFD60A]" />
              </div>
              <span className="text-sm font-medium text-white/95">Pedidos en vivo</span>
            </div>
            <div className="flex items-center gap-3.5">
              <div className="w-9 h-9 rounded-lg bg-[#FFD60A]/15 border border-[#FFD60A]/25 backdrop-blur-xs flex items-center justify-center shrink-0">
                <Users size={16} className="text-[#FFD60A]" />
              </div>
              <span className="text-sm font-medium text-white/95">Repartidores y restaurantes</span>
            </div>
            <div className="flex items-center gap-3.5">
              <div className="w-9 h-9 rounded-lg bg-[#FFD60A]/15 border border-[#FFD60A]/25 backdrop-blur-xs flex items-center justify-center shrink-0">
                <CreditCard size={16} className="text-[#FFD60A]" />
              </div>
              <span className="text-sm font-medium text-white/95">Pagos y reportes</span>
            </div>
          </div>
        </div>

        {/* Footer */}
        <div className="relative z-10 border-t border-white/15 pt-4 mt-6">
          <p className="text-xs text-white/65 font-medium">© 2026 Jagoo · Todos los derechos reservados</p>
        </div>
      </div>

      {/* Panel derecho – malla de degradado suave en movimiento lento + tarjeta limpia */}
      <div className="relative z-10 flex-1 flex flex-col items-center justify-center px-5 py-10 overflow-hidden">
        {/* Malla de degradado suave moviéndose lento */}
        <div
          aria-hidden="true"
          className="pointer-events-none hidden lg:block absolute -inset-24 jagoo-mesh-drift"
          style={{
            background:
              'radial-gradient(circle at 22% 18%, rgba(11,66,34,0.08), transparent 42%), radial-gradient(circle at 84% 26%, rgba(255,214,10,0.13), transparent 40%), radial-gradient(circle at 72% 84%, rgba(11,66,34,0.07), transparent 45%)',
          }}
        />

        {/* Logo compacto solo en móvil */}
        <div className="relative z-10 lg:hidden flex items-center gap-3 mb-7 jagoo-stagger">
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
          className={`relative z-10 w-full max-w-[420px] bg-white/95 backdrop-blur-md rounded-2xl shadow-[0_18px_48px_rgba(11,66,34,0.11)] border border-white/80 overflow-hidden ${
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
