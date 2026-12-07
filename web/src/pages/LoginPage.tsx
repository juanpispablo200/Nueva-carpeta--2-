import { useState, useEffect } from 'react'
import { useNavigate, Link } from 'react-router-dom'
import {
  Mail, Lock, Eye, EyeOff, AlertCircle, ArrowLeft, ArrowRight, Package,
  Activity, Users, CreditCard, Check, ShieldCheck, Store
} from 'lucide-react'
import { supabase, getMyProfile } from '../lib/supabase'
import { ROLE_HOME } from '../lib/nav'
import LoginCityScene from '../components/auth/LoginCityScene'

export type LoginPortal = 'admin' | 'negocio'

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

export default function LoginPage({ portal = 'negocio' }: { portal?: LoginPortal }) {
  const navigate = useNavigate()
  const reducedMotion = useReducedMotion()
  const isAdminPortal = portal === 'admin'

  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPass, setShowPass] = useState(false)
  const [rememberMe, setRememberMe] = useState(true)
  const [error, setError] = useState('')
  const [shakeKey, setShakeKey] = useState(0)
  const [loading, setLoading] = useState(false)
  const [mode, setMode] = useState<'login' | 'reset'>('login')
  const [resetSent, setResetSent] = useState(false)
  const [tabHidden, setTabHidden] = useState(false)
  const [parallax, setParallax] = useState({ x: 0, y: 0 })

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

      if (isAdminPortal && profile.role !== 'admin') {
        await supabase.auth.signOut()
        throw new Error('Esta página es exclusiva para Administradores. Ingresa por el Portal de Locales.')
      }
      if (!isAdminPortal && profile.role !== 'restaurant') {
        await supabase.auth.signOut()
        throw new Error(
          profile.role === 'admin'
            ? 'Tu cuenta es de Administrador. Ingresa por el Portal Administrador (/admin/login).'
            : 'Esta página es exclusiva para Locales y Comercios afiliados.'
        )
      }

      const returnUrl = sessionStorage.getItem('returnUrl')
      sessionStorage.removeItem('returnUrl')
      const safeReturn =
        returnUrl && ((isAdminPortal && returnUrl.startsWith('/admin')) || (!isAdminPortal && returnUrl.startsWith('/restaurant')))
          ? returnUrl
          : null
      navigate(safeReturn || ROLE_HOME[profile.role], { replace: true })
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

  return (
    <div
      onMouseMove={handleMouseMove}
      onMouseLeave={() => setParallax({ x: 0, y: 0 })}
      className={`min-h-screen flex items-stretch bg-[#0B4222] font-sans relative overflow-hidden ${
        tabHidden ? 'jagoo-paused' : ''
      }`}
    >
      {/* Escena animada de ciudad con rutas amarillas y motos en TODA la pantalla */}
      <LoginCityScene
        parallax={parallax}
        paused={tabHidden}
        reducedMotion={reducedMotion}
      />

      {/* Degradado oscuro sutil a la izquierda y abajo para legibilidad impecable */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-0"
        style={{
          background:
            'linear-gradient(90deg, rgba(6,34,17,0.88) 0%, rgba(11,66,34,0.52) 45%, rgba(11,66,34,0.24) 100%), linear-gradient(0deg, rgba(6,34,17,0.75) 0%, rgba(11,66,34,0.12) 38%, rgba(11,66,34,0.08) 100%)',
        }}
      />

      {/* Columna izquierda – identidad corporativa centrada sobre el mapa (solo desktop) */}
      <div className="hidden lg:flex flex-col justify-center w-[48%] max-w-[640px] shrink-0 px-12 py-11 relative z-10">
        <div>
          {/* Logo */}
          <div className="flex items-center gap-3.5 mb-12 jagoo-stagger" style={{ animationDelay: '0ms' }}>
            <div className="w-11 h-11 rounded-xl bg-[#FFD60A] flex items-center justify-center shadow-lg">
              {isAdminPortal
                ? <ShieldCheck size={22} color="#0B4222" strokeWidth={2.5} />
                : <Store size={21} color="#0B4222" strokeWidth={2.5} />}
            </div>
            <div>
              <span className="font-display font-extrabold text-white text-xl leading-none block">Jagoo</span>
              <span className="text-[11px] text-[#FFD60A]/95 font-bold tracking-[0.12em] uppercase mt-1 block">
                {isAdminPortal ? 'Portal Administrador' : 'Portal de Locales'}
              </span>
            </div>
          </div>

          {/* Titular escalonado + brillo único */}
          <h2 className="font-display text-[40px] font-extrabold text-white leading-[1.12] mb-5 max-w-[440px]">
            <span className="block jagoo-stagger" style={{ animationDelay: '90ms' }}>
              {isAdminPortal ? 'Control central de' : 'Atiende tus pedidos'}
            </span>
            <span
              className="relative inline-block overflow-hidden text-[#FFD60A] jagoo-stagger"
              style={{ animationDelay: '200ms' }}
            >
              {isAdminPortal ? 'toda la operación' : 'al instante'}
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
            className="text-white/80 text-[15px] leading-relaxed max-w-[390px] mb-10 jagoo-stagger"
            style={{ animationDelay: '280ms' }}
          >
            {isAdminPortal
              ? 'Supervisa pedidos en tiempo real, valida pagos, aprueba repartidores y administra todos los locales.'
              : 'Recibe pedidos en vivo, actualiza tu menú, chatea con clientes y controla el estado de tu local.'}
          </p>

          {/* 3 pilares clave */}
          <div className="space-y-4 jagoo-stagger" style={{ animationDelay: '360ms' }}>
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
      </div>

      {/* Columna derecha – tarjeta blanca flotando sobre el mismo fondo animado */}
      <div className="relative z-10 flex-1 flex flex-col items-center justify-center px-5 py-10">
        {/* Logo compacto solo en móvil */}
        <div className="lg:hidden flex items-center gap-3 mb-7 jagoo-stagger">
          <div className="w-10 h-10 rounded-xl bg-[#FFD60A] flex items-center justify-center shadow-md">
            <Package size={19} color="#0B4222" strokeWidth={2.5} />
          </div>
          <div>
            <span className="font-display font-extrabold text-white text-lg leading-none block">Jagoo</span>
            <span className="text-[10px] text-[#FFD60A]/90 font-bold tracking-wider uppercase">
              {isAdminPortal ? 'Portal Administrador' : 'Portal de Locales'}
            </span>
          </div>
        </div>

        <div
          key={shakeKey > 0 ? `shake-${shakeKey}` : 'card-initial'}
          className={`w-full max-w-[420px] bg-white/95 backdrop-blur-md rounded-2xl shadow-[0_24px_60px_rgba(0,0,0,0.32)] border border-white/80 overflow-hidden ${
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
                  <span className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-[11px] font-bold mb-2.5 ${
                    isAdminPortal
                      ? 'bg-[#0B4222] text-[#FFD60A]'
                      : 'bg-emerald-50 text-[#0B4222] border border-emerald-200'
                  }`}>
                    {isAdminPortal ? <ShieldCheck size={12} /> : <Store size={12} />}
                    {isAdminPortal ? 'Acceso Administrador' : 'Acceso Locales y Comercios'}
                  </span>
                  <h1 className="font-display text-[26px] font-extrabold text-neutral-900 leading-tight mb-1">
                    {isAdminPortal ? 'Panel Administrador' : 'Bienvenido a tu local'}
                  </h1>
                  <p className="text-sm text-neutral-600">
                    {isAdminPortal
                      ? 'Ingresa tus credenciales de administración.'
                      : 'Ingresa el correo y contraseña de tu negocio.'}
                  </p>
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
                  className="mt-5 pt-4 border-t border-neutral-100 flex flex-col items-center gap-2 text-[11px] text-neutral-500 jagoo-stagger"
                  style={{ animationDelay: '400ms' }}
                >
                  <div className="flex items-center gap-1.5">
                    <Lock size={12} />
                    <span>{isAdminPortal ? 'Uso exclusivo de administración Jagoo' : 'Acceso exclusivo para locales afiliados'}</span>
                  </div>
                  <Link
                    to={isAdminPortal ? '/negocio/login' : '/admin/login'}
                    className="text-xs font-semibold text-[#0B4222] hover:underline"
                  >
                    {isAdminPortal ? '¿Eres un local? Ir al Portal de Locales →' : 'Acceso Administrador →'}
                  </Link>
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
