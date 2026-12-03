import { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  Mail, Lock, Eye, EyeOff, AlertCircle, ArrowLeft, Package,
  Activity, Users, CreditCard, Check
} from 'lucide-react'
import { supabase, getMyProfile } from '../lib/supabase'
import { ROLE_HOME } from '../lib/nav'

export default function LoginPage() {
  const navigate = useNavigate()
  const [email,      setEmail]      = useState('')
  const [password,   setPassword]   = useState('')
  const [showPass,   setShowPass]   = useState(false)
  const [rememberMe, setRememberMe] = useState(true)
  const [error,      setError]      = useState('')
  const [loading,    setLoading]    = useState(false)
  const [mode,       setMode]       = useState<'login' | 'reset'>('login')
  const [resetSent,  setResetSent]  = useState(false)

  useEffect(() => {
    const authError = sessionStorage.getItem('authError')
    if (authError) {
      setError(authError)
      sessionStorage.removeItem('authError')
    }
  }, [])

  async function handleLogin(e: React.FormEvent) {
    e.preventDefault()
    setError(''); setLoading(true)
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
      else if (msg.toLowerCase().includes('network'))  setError('Sin conexión. Verifica tu internet')
      else setError(msg)
    } finally { setLoading(false) }
  }

  async function handleResetPassword(e: React.FormEvent) {
    e.preventDefault()
    setError(''); setLoading(true)
    try {
      const { error } = await supabase.auth.resetPasswordForEmail(email, {
        redirectTo: `${window.location.origin}/reset-password`,
      })
      if (error) throw error
      setResetSent(true)
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Error al enviar el correo')
    } finally { setLoading(false) }
  }

  return (
    <div className="min-h-screen flex items-stretch bg-[#F5F6F5]">
      {/* Panel izquierdo – branding corporativo (desktop) */}
      <div className="hidden lg:flex flex-col justify-between w-[44%] max-w-[560px] shrink-0 bg-[#0B3F22] px-12 py-11 relative overflow-hidden">
        {/* Aros geométricos sutiles */}
        <div className="pointer-events-none absolute -top-24 -right-24 w-[380px] h-[380px] rounded-full border-[44px] border-white/[0.04]" />
        <div className="pointer-events-none absolute -bottom-28 -left-24 w-[320px] h-[320px] rounded-full bg-white/[0.03]" />

        <div className="relative z-10">
          {/* Logo superior */}
          <div className="flex items-center gap-3.5 mb-20">
            <div className="w-11 h-11 rounded-xl bg-[#FFD600] flex items-center justify-center shadow-md">
              <Package size={21} color="#0B3F22" strokeWidth={2.5} />
            </div>
            <div>
              <span className="font-display font-extrabold text-white text-xl leading-none block">Jagoo</span>
              <span className="text-[11px] text-[#FFD600]/90 font-bold tracking-[0.12em] uppercase mt-1 block">
                Panel de gestión
              </span>
            </div>
          </div>

          <h2 className="font-display text-[36px] font-extrabold text-white leading-[1.15] mb-5">
            Gestiona tu operación{' '}
            <span className="text-[#FFD600] block">con precisión</span>
          </h2>
          <p className="text-white/75 text-[15px] leading-relaxed max-w-[380px] mb-10">
            Monitorea pedidos en tiempo real, administra repartidores, restaurantes y pagos desde un solo lugar.
          </p>

          {/* 3 pilares clave */}
          <div className="space-y-4">
            <div className="flex items-center gap-3.5">
              <div className="w-9 h-9 rounded-lg bg-[#FFD600]/15 border border-[#FFD600]/20 flex items-center justify-center shrink-0">
                <Activity size={17} className="text-[#FFD600]" />
              </div>
              <span className="text-sm font-medium text-white/90">Pedidos en vivo</span>
            </div>
            <div className="flex items-center gap-3.5">
              <div className="w-9 h-9 rounded-lg bg-[#FFD600]/15 border border-[#FFD600]/20 flex items-center justify-center shrink-0">
                <Users size={17} className="text-[#FFD600]" />
              </div>
              <span className="text-sm font-medium text-white/90">Repartidores y restaurantes</span>
            </div>
            <div className="flex items-center gap-3.5">
              <div className="w-9 h-9 rounded-lg bg-[#FFD600]/15 border border-[#FFD600]/20 flex items-center justify-center shrink-0">
                <CreditCard size={17} className="text-[#FFD600]" />
              </div>
              <span className="text-sm font-medium text-white/90">Pagos y reportes</span>
            </div>
          </div>
        </div>

        {/* Footer */}
        <div className="relative z-10 border-t border-white/10 pt-5">
          <p className="text-xs text-white/45 font-medium">© 2026 Jagoo · Todos los derechos reservados</p>
        </div>
      </div>

      {/* Panel derecho – tarjeta blanca con acento amarillo superior */}
      <div className="flex-1 flex flex-col items-center justify-center px-5 py-10">
        {/* Logo compacto solo en móvil */}
        <div className="lg:hidden flex items-center gap-3 mb-7">
          <div className="w-10 h-10 rounded-xl bg-[#0B3F22] flex items-center justify-center shadow-sm">
            <Package size={19} color="#FFD600" strokeWidth={2.5} />
          </div>
          <div>
            <span className="font-display font-extrabold text-[#0B3F22] text-lg leading-none block">Jagoo</span>
            <span className="text-[10px] text-neutral-500 font-bold tracking-wider uppercase">Panel de gestión</span>
          </div>
        </div>

        <div className="w-full max-w-[420px] bg-white rounded-2xl shadow-[0_12px_36px_rgba(11,63,34,0.08)] border border-black/[0.06] overflow-hidden animate-in">
          {/* Barra superior amarilla característica */}
          <div className="h-1.5 w-full bg-[#FFD600]" />

          <div className="p-8 sm:p-9">
            {resetSent ? (
              <div className="text-center space-y-5">
                <div className="w-16 h-16 mx-auto rounded-full bg-emerald-100 flex items-center justify-center">
                  <Mail size={28} className="text-[#0B4A26]" />
                </div>
                <div>
                  <h2 className="font-display text-2xl font-bold text-neutral-900 mb-2">Revisa tu correo</h2>
                  <p className="text-sm text-neutral-500">
                    Te enviamos un enlace a <strong>{email}</strong> para restablecer tu contraseña.
                  </p>
                </div>
                <button
                  onClick={() => { setMode('login'); setResetSent(false) }}
                  className="w-full py-3 rounded-xl bg-[#0B4A26] hover:bg-[#08391D] text-white font-bold text-sm transition-colors"
                >
                  Volver al inicio de sesión
                </button>
              </div>
            ) : mode === 'login' ? (
              <>
                <div className="mb-7">
                  <h1 className="font-display text-[26px] font-extrabold text-neutral-900 leading-tight mb-1">
                    Bienvenido
                  </h1>
                  <p className="text-sm text-neutral-500">Ingresa tus credenciales para continuar.</p>
                </div>

                <form onSubmit={handleLogin} className="space-y-4">
                  <div>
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
                      className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-neutral-300 bg-white text-neutral-900 placeholder:text-neutral-500 focus:outline-none focus:ring-2 focus:ring-[#0B4A26]/20 focus:border-[#0B4A26] transition"
                    />
                  </div>

                  <div>
                    <div className="flex items-center justify-between mb-1.5">
                      <label htmlFor="login-password" className="block text-xs font-semibold text-neutral-700">
                        Contraseña
                      </label>
                      <button
                        type="button"
                        onClick={() => setMode('reset')}
                        className="text-xs text-[#0B4A26] hover:underline font-semibold"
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
                        className="w-full px-3.5 pr-10 py-2.5 text-sm rounded-xl border border-neutral-300 bg-white text-neutral-900 placeholder:text-neutral-500 focus:outline-none focus:ring-2 focus:ring-[#0B4A26]/20 focus:border-[#0B4A26] transition"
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
                  <label className="flex items-center gap-2.5 cursor-pointer select-none pt-1">
                    <button
                      type="button"
                      role="checkbox"
                      aria-checked={rememberMe}
                      onClick={() => setRememberMe(!rememberMe)}
                      className={`w-4 h-4 rounded flex items-center justify-center border transition-colors ${
                        rememberMe
                          ? 'bg-[#0B4A26] border-[#0B4A26] text-white'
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

                  <button
                    type="submit"
                    disabled={loading}
                    className="w-full py-3 rounded-xl bg-[#0B4A26] hover:bg-[#08391D] disabled:opacity-60 text-white text-sm font-bold shadow-sm transition-colors mt-1"
                  >
                    {loading ? (
                      <span className="flex items-center justify-center gap-2">
                        <svg className="animate-spin w-4 h-4" viewBox="0 0 24 24" fill="none">
                          <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                          <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8v8z" />
                        </svg>
                        Verificando...
                      </span>
                    ) : 'Ingresar al panel'}
                  </button>
                </form>

                <div className="mt-5 pt-4 border-t border-neutral-100 flex items-center justify-center gap-1.5 text-[11px] text-neutral-400">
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

                <div className="mb-6">
                  <h1 className="font-display text-2xl font-extrabold text-neutral-900 mb-1">Recuperar acceso</h1>
                  <p className="text-sm text-neutral-500">Te enviaremos un enlace a tu correo</p>
                </div>

                <form onSubmit={handleResetPassword} className="space-y-4">
                  <div>
                    <label className="block text-xs font-semibold text-neutral-700 mb-1.5">Correo electrónico</label>
                    <input
                      type="email"
                      required
                      value={email}
                      onChange={e => setEmail(e.target.value)}
                      placeholder="nombre@empresa.com"
                      autoComplete="email"
                      className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-neutral-300 bg-white text-neutral-900 placeholder:text-neutral-400 focus:outline-none focus:ring-2 focus:ring-[#0B4A26]/20 focus:border-[#0B4A26] transition"
                    />
                  </div>

                  {error && (
                    <div className="flex items-start gap-2.5 p-3 rounded-xl bg-red-50 border border-red-100">
                      <AlertCircle size={15} className="text-red-600 mt-0.5 shrink-0" />
                      <p className="text-xs font-medium text-red-700">{error}</p>
                    </div>
                  )}

                  <button
                    type="submit"
                    disabled={loading}
                    className="w-full py-3 rounded-xl bg-[#0B4A26] hover:bg-[#08391D] disabled:opacity-60 text-white text-sm font-bold transition-colors"
                  >
                    {loading ? 'Enviando...' : 'Enviar enlace de recuperación'}
                  </button>
                </form>
              </>
            )}
          </div>
        </div>
      </div>
    </div>
  )
}
