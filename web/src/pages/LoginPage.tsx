import { useState, useEffect } from 'react'
import { useNavigate, Link } from 'react-router-dom'
import {
  Eye, EyeOff, AlertCircle, ArrowLeft, ArrowRight,
  BarChart2, Store, Sun
} from 'lucide-react'
import { supabase, getMyProfile } from '../lib/supabase'
import { ROLE_HOME } from '../lib/nav'
import { SUPPORT_EMAIL } from '../lib/contact'

export type LoginPortal = 'admin' | 'negocio'

function StorefrontIllustration({ isAdmin }: { isAdmin: boolean }) {
  const accent = isAdmin ? '#1E355E' : '#008A44'
  const softFill = isAdmin ? '#E8EEF8' : '#E6F5EE'

  return (
    <svg
      viewBox="0 0 180 118"
      className="w-36 h-24 mx-auto"
      fill="none"
      aria-hidden="true"
    >
      {/* Toldo superior rayado */}
      <path d="M34 16H146L154 38H26L34 16Z" fill={accent} />
      <line x1="60" y1="16" x2="55" y2="38" stroke="#F4F6F4" strokeWidth="2.5" />
      <line x1="90" y1="16" x2="90" y2="38" stroke="#F4F6F4" strokeWidth="2.5" />
      <line x1="120" y1="16" x2="125" y2="38" stroke="#F4F6F4" strokeWidth="2.5" />

      {/* Fachada blanca del local */}
      <rect
        x="38"
        y="38"
        width="104"
        height="62"
        rx="4"
        fill="#FFFFFF"
        stroke={accent}
        strokeWidth="2.5"
      />

      {/* Puerta izquierda */}
      <rect
        x="52"
        y="56"
        width="24"
        height="44"
        rx="2"
        fill={softFill}
        stroke={accent}
        strokeWidth="2"
      />

      {/* Ventana / mostrador derecho */}
      <circle
        cx="110"
        cy="68"
        r="11"
        fill={softFill}
        stroke={accent}
        strokeWidth="2.5"
      />
      <line
        x1="96"
        y1="88"
        x2="124"
        y2="88"
        stroke={accent}
        strokeWidth="3"
        strokeLinecap="round"
      />

      {/* Base del piso */}
      <line
        x1="20"
        y1="100"
        x2="160"
        y2="100"
        stroke={accent}
        strokeWidth="2.5"
        strokeLinecap="round"
      />
    </svg>
  )
}

export default function LoginPage({ portal = 'negocio' }: { portal?: LoginPortal }) {
  const navigate = useNavigate()
  const isAdminPortal = portal === 'admin'

  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPass, setShowPass] = useState(false)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const [mode, setMode] = useState<'login' | 'reset'>('login')
  const [resetSent, setResetSent] = useState(false)

  useEffect(() => {
    const authError = sessionStorage.getItem('authError')
    if (authError) {
      setError(authError)
      sessionStorage.removeItem('authError')
    }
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
    } finally {
      setLoading(false)
    }
  }

  const accentBadge = isAdminPortal ? 'bg-[#1E355E]' : 'bg-[#008A44]'
  const accentText = isAdminPortal ? 'text-[#1E355E]' : 'text-[#008A44]'
  const accentBtn = isAdminPortal
    ? 'bg-[#1E355E] hover:bg-[#172A4B]'
    : 'bg-[#008A44] hover:bg-[#00AF57]'
  const accentInput = isAdminPortal
    ? 'focus:border-[#1E355E] focus:ring-2 focus:ring-[#1E355E]/15'
    : 'focus:border-[#00AF57] focus:ring-2 focus:ring-[#00AF57]/15'

  const highlights = isAdminPortal
    ? [
        {
          icon: BarChart2,
          text: 'Supervisa negocios, usuarios y pedidos desde un solo panel.',
        },
        {
          icon: Store,
          text: 'Aprueba y gestiona los negocios registrados en la plataforma.',
        },
        {
          icon: Sun,
          text: 'Consulta reportes de ventas y actividad cuando los necesites.',
        },
      ]
    : [
        {
          icon: BarChart2,
          text: 'Revisa tus pedidos y ventas, y entiende qué productos piden más tus clientes.',
        },
        {
          icon: Store,
          text: 'Recibe y gestiona los pedidos en tiempo real, desde cualquier dispositivo.',
        },
        {
          icon: Sun,
          text: 'Actualiza tu menú, precios y horarios de atención de forma fácil.',
        },
      ]

  const supportSubject = isAdminPortal
    ? 'Solicitud de acceso Administrador Jagoo'
    : 'Quiero registrar mi negocio en Jagoo'

  const supportHref = `mailto:${SUPPORT_EMAIL}?subject=${encodeURIComponent(supportSubject)}`

  return (
    <div className="min-h-screen bg-white text-neutral-900 font-sans p-3 sm:p-5 flex items-stretch">
      <div className="w-full max-w-[1400px] mx-auto grid grid-cols-1 lg:grid-cols-2 gap-4">
        {/* Columna izquierda — tarjeta informativa clara (#F4F6F4) igual a referencia */}
        <section className="hidden lg:flex flex-col items-center justify-center bg-[#F4F6F4] rounded-[24px] px-12 py-12">
          <div className="w-full max-w-[380px]">
            <div className="mb-8">
              <StorefrontIllustration isAdmin={isAdminPortal} />
            </div>

            <h2 className="font-display text-[28px] font-bold text-neutral-900 leading-[1.2] mb-7">
              {isAdminPortal ? (
                <>
                  Administra toda la
                  <br />
                  plataforma Jagoo
                </>
              ) : (
                <>
                  Haz crecer tu negocio con
                  <br />
                  Jagoo Portal
                </>
              )}
            </h2>

            <ul className="space-y-5">
              {highlights.map(({ icon: Icon, text }, idx) => (
                <li key={idx} className="flex items-start gap-4">
                  <span className="w-10 h-10 rounded-full bg-white shadow-[0_1px_3px_rgba(0,0,0,0.06)] flex items-center justify-center shrink-0 mt-0.5">
                    <Icon size={17} className={accentText} />
                  </span>
                  <p className="text-[14px] text-neutral-600 leading-relaxed">{text}</p>
                </li>
              ))}
            </ul>
          </div>
        </section>

        {/* Columna derecha — formulario blanco limpio con logo oficial negro */}
        <section className="flex flex-col justify-between bg-white px-4 sm:px-10 py-5 sm:py-6">
          {/* Header superior: Logo negro + Pill Admin/Negocios + indicador ES */}
          <header className="flex items-center justify-between w-full">
            <div className="flex items-center gap-2.5">
              <img
                src="/jagoo-logo-black.png"
                alt="Jagoo"
                className="h-6 sm:h-7 w-auto object-contain"
              />
              <span
                className={`inline-flex items-center px-3 py-0.5 rounded-full text-[11px] font-bold text-white tracking-wide ${accentBadge}`}
              >
                {isAdminPortal ? 'Admin' : 'Negocios'}
              </span>
            </div>

            <span
              className="w-10 h-10 rounded-full border border-neutral-200 flex items-center justify-center text-xs font-semibold text-neutral-800 select-none"
              title="Idioma: Español"
            >
              ES
            </span>
          </header>

          {/* Contenido central del formulario */}
          <main className="w-full max-w-[390px] mx-auto my-auto py-10">
            {resetSent ? (
              <div className="text-center space-y-5">
                <div className="w-14 h-14 mx-auto rounded-full bg-[#F4F6F4] flex items-center justify-center">
                  <Store size={24} className={accentText} />
                </div>
                <div>
                  <h1 className="font-display text-2xl font-bold text-neutral-900 mb-2">
                    Revisa tu correo
                  </h1>
                  <p className="text-sm text-neutral-600">
                    Te enviamos un enlace a <strong>{email}</strong> para restablecer tu contraseña.
                  </p>
                </div>
                <button
                  onClick={() => { setMode('login'); setResetSent(false) }}
                  className={`w-full py-3 rounded-xl text-white font-semibold text-sm transition-colors ${accentBtn}`}
                >
                  Volver al inicio de sesión
                </button>
              </div>
            ) : mode === 'login' ? (
              <>
                <h1 className="font-display text-[28px] font-bold text-neutral-900 leading-[1.2] mb-7">
                  {isAdminPortal ? (
                    <>
                      Acceso para
                      <br />
                      administradores
                    </>
                  ) : (
                    <>
                      Inicia sesión con tu correo
                      <br />
                      electrónico
                    </>
                  )}
                </h1>

                <form onSubmit={handleLogin} className="space-y-4">
                  <div>
                    <label
                      htmlFor="login-email"
                      className="block text-xs font-medium text-neutral-600 mb-1.5"
                    >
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
                      className={`w-full px-3.5 py-2.5 text-sm rounded-xl border border-neutral-200 bg-white text-neutral-900 placeholder:text-neutral-400 focus:outline-none transition-all ${accentInput}`}
                    />
                  </div>

                  <div>
                    <label
                      htmlFor="login-password"
                      className="block text-xs font-medium text-neutral-600 mb-1.5"
                    >
                      Contraseña
                    </label>
                    <div className="relative">
                      <input
                        id="login-password"
                        type={showPass ? 'text' : 'password'}
                        required
                        value={password}
                        onChange={e => setPassword(e.target.value)}
                        placeholder="Tu contraseña"
                        autoComplete="current-password"
                        className={`w-full px-3.5 pr-10 py-2.5 text-sm rounded-xl border border-neutral-200 bg-white text-neutral-900 placeholder:text-neutral-400 focus:outline-none transition-all ${accentInput}`}
                      />
                      <button
                        type="button"
                        aria-label={showPass ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                        onClick={() => setShowPass(!showPass)}
                        className="absolute right-3 top-1/2 -translate-y-1/2 text-neutral-500 hover:text-neutral-800 transition-colors"
                      >
                        {showPass ? <EyeOff size={17} /> : <Eye size={17} />}
                      </button>
                    </div>
                    <div className="flex justify-end mt-1.5">
                      <button
                        type="button"
                        onClick={() => setMode('reset')}
                        className={`text-xs font-semibold underline underline-offset-2 ${accentText}`}
                      >
                        ¿Olvidaste tu contraseña?
                      </button>
                    </div>
                  </div>

                  {error && (
                    <div className="flex items-start gap-2.5 p-3 rounded-xl bg-red-50 border border-red-100">
                      <AlertCircle size={15} className="text-red-600 mt-0.5 shrink-0" />
                      <p className="text-xs font-medium text-red-700">{error}</p>
                    </div>
                  )}

                  <div className="pt-1">
                    <button
                      type="submit"
                      disabled={loading}
                      className={`w-full py-3 rounded-xl disabled:opacity-60 text-white text-sm font-semibold shadow-sm transition-colors flex items-center justify-center gap-2 ${accentBtn}`}
                    >
                      {loading ? 'Verificando...' : 'Iniciar sesión'}
                    </button>
                  </div>

                  <p className="text-[11px] text-neutral-500 text-center leading-relaxed pt-1">
                    Al continuar, reconoces que tus datos personales se procesarán de acuerdo con la{' '}
                    <Link to="/privacy" className={`underline ${accentText}`}>
                      Política de privacidad
                    </Link>
                    .
                  </p>
                </form>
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
                  <h1 className="font-display text-2xl font-bold text-neutral-900 mb-1">
                    Recuperar acceso
                  </h1>
                  <p className="text-sm text-neutral-600">Te enviaremos un enlace a tu correo</p>
                </div>

                <form onSubmit={handleResetPassword} className="space-y-4">
                  <div>
                    <label htmlFor="reset-email" className="block text-xs font-medium text-neutral-600 mb-1.5">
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
                      className={`w-full px-3.5 py-2.5 text-sm rounded-xl border border-neutral-200 bg-white text-neutral-900 placeholder:text-neutral-400 focus:outline-none transition-all ${accentInput}`}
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
                    className={`w-full py-3 rounded-xl disabled:opacity-60 text-white text-sm font-semibold transition-colors flex items-center justify-center gap-2 ${accentBtn}`}
                  >
                    <span>{loading ? 'Enviando...' : 'Enviar enlace de recuperación'}</span>
                    {!loading && <ArrowRight size={15} />}
                  </button>
                </form>
              </>
            )}
          </main>

          {/* Pie de página: Solicitar acceso / Registrar negocio + cambio rápido de portal */}
          <footer className="text-center space-y-2 pb-2">
            <p className="text-sm text-neutral-700">
              {isAdminPortal ? '¿Necesitas acceso? ' : '¿No tienes una cuenta? '}
              <a
                href={supportHref}
                className={`font-semibold underline underline-offset-2 ${accentText}`}
              >
                {isAdminPortal ? 'Solicítalo al equipo de Jagoo' : 'Registra tu negocio en Jagoo'}
              </a>
            </p>
            <div>
              <Link
                to={isAdminPortal ? '/negocio/login' : '/admin/login'}
                className="text-xs text-neutral-500 hover:text-neutral-800 hover:underline"
              >
                {isAdminPortal ? '¿Eres un comercio? Ir al Portal de Negocios →' : 'Acceso Administrador →'}
              </Link>
            </div>
          </footer>
        </section>
      </div>
    </div>
  )
}
