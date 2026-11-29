import { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import { Mail, Lock, Eye, EyeOff, AlertCircle, ArrowLeft, Package } from 'lucide-react'
import { supabase, getMyProfile } from '../lib/supabase'
import { ROLE_HOME } from '../lib/nav'

export default function LoginPage() {
  const navigate = useNavigate()
  const [email,    setEmail]    = useState('')
  const [password, setPassword] = useState('')
  const [showPass, setShowPass] = useState(false)
  const [error,    setError]    = useState('')
  const [loading,  setLoading]  = useState(false)
  const [mode,     setMode]     = useState<'login' | 'reset'>('login')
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
      if (msg.toLowerCase().includes('invalid login')) setError('Email o contraseña incorrectos')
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
    <div className="min-h-screen flex items-stretch">
      {/* Left panel – branding (desktop only) */}
      <div className="hidden lg:flex flex-col justify-between w-[420px] shrink-0 bg-[#063D1E] p-10 relative overflow-hidden">
        {/* Background pattern */}
        <div className="absolute inset-0 opacity-10 pointer-events-none"
          style={{ backgroundImage: 'radial-gradient(circle at 20% 80%, #FFD600 0%, transparent 60%), radial-gradient(circle at 80% 20%, #0B5D2E 0%, transparent 50%)' }} />

        <div className="relative z-10">
          {/* Logo */}
          <div className="flex items-center gap-3 mb-12">
            <div className="w-12 h-12 rounded-2xl bg-[#FFD600] flex items-center justify-center shadow-lg">
              <Package size={22} color="#063D1E" strokeWidth={2.5} />
            </div>
            <div>
              <span className="font-display font-extrabold text-white text-xl leading-none block">Jagoo</span>
              <span className="text-xs text-emerald-300/70 font-semibold tracking-wider uppercase">Panel de gestión</span>
            </div>
          </div>

          <h2 className="font-display text-3xl font-bold text-white leading-snug mb-4">
            Gestiona tu operación <span className="text-[#FFD600]">con precisión</span>
          </h2>
          <p className="text-emerald-200/70 text-sm leading-relaxed">
            Monitorea pedidos en tiempo real, administra repartidores, restaurantes y pagos desde un solo lugar.
          </p>
        </div>

        {/* Footer branding */}
        <div className="relative z-10">
          <div className="border-t border-white/10 pt-6">
            <p className="text-xs text-emerald-200/40 font-medium">© 2025 Jagoo · Todos los derechos reservados</p>
          </div>
        </div>
      </div>

      {/* Right panel – form */}
      <div className="flex-1 flex items-center justify-center bg-[var(--color-bg)] px-6 py-12">
        <div className="w-full max-w-[400px] animate-in">

          {/* Mobile logo */}
          <div className="lg:hidden flex items-center gap-3 mb-10">
            <div className="w-10 h-10 rounded-xl bg-[#063D1E] flex items-center justify-center">
              <Package size={18} color="#FFD600" strokeWidth={2.5} />
            </div>
            <span className="font-display font-bold text-[var(--color-ink)] text-lg">Jagoo Panel</span>
          </div>

          {/* Reset sent confirmation */}
          {resetSent ? (
            <div className="text-center space-y-5">
              <div className="w-16 h-16 mx-auto rounded-full bg-emerald-100 flex items-center justify-center">
                <Mail size={28} className="text-[var(--color-brand-700)]" />
              </div>
              <div>
                <h2 className="font-display text-2xl font-bold text-[var(--color-ink)] mb-2">Revisa tu correo</h2>
                <p className="text-sm text-[var(--color-ink-muted)]">
                  Te enviamos un enlace a <strong>{email}</strong> para restablecer tu contraseña.
                </p>
              </div>
              <button
                onClick={() => { setMode('login'); setResetSent(false) }}
                className="btn-primary w-full justify-center py-2.5"
              >
                Volver al inicio de sesión
              </button>
            </div>
          ) : mode === 'login' ? (
            <>
              <div className="mb-8">
                <h1 className="font-display text-3xl font-bold text-[var(--color-ink)] mb-1">Bienvenido</h1>
                <p className="text-sm text-[var(--color-ink-muted)]">Ingresa tus credenciales para continuar</p>
              </div>

              <form onSubmit={handleLogin} className="space-y-5">
                <div>
                  <label className="block text-xs font-bold text-[var(--color-ink)] uppercase tracking-wide mb-2">
                    Email
                  </label>
                  <div className="relative">
                    <Mail size={15} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-[var(--color-ink-sub)]" />
                    <input
                      type="email" required value={email} onChange={e => setEmail(e.target.value)}
                      placeholder="tu@email.com" autoComplete="email"
                      className="input pl-10 py-3 rounded-xl"
                    />
                  </div>
                </div>

                <div>
                  <div className="flex items-center justify-between mb-2">
                    <label className="block text-xs font-bold text-[var(--color-ink)] uppercase tracking-wide">
                      Contraseña
                    </label>
                    <button
                      type="button"
                      onClick={() => setMode('reset')}
                      className="text-xs text-[var(--color-brand-700)] hover:underline font-semibold"
                    >
                      ¿Olvidaste tu contraseña?
                    </button>
                  </div>
                  <div className="relative">
                    <Lock size={15} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-[var(--color-ink-sub)]" />
                    <input
                      type={showPass ? 'text' : 'password'} required value={password}
                      onChange={e => setPassword(e.target.value)}
                      placeholder="••••••••" autoComplete="current-password"
                      className="input pl-10 pr-10 py-3 rounded-xl"
                    />
                    <button
                      type="button"
                      onClick={() => setShowPass(!showPass)}
                      className="absolute right-3.5 top-1/2 -translate-y-1/2 text-[var(--color-ink-sub)] hover:text-[var(--color-ink)] transition-colors"
                    >
                      {showPass ? <EyeOff size={15} /> : <Eye size={15} />}
                    </button>
                  </div>
                </div>

                {error && (
                  <div className="flex items-start gap-3 p-3.5 rounded-xl bg-[var(--color-error-bg)] border border-red-100">
                    <AlertCircle size={16} className="text-red-600 mt-0.5 shrink-0" />
                    <p className="text-xs font-medium text-[var(--color-error-text)]">{error}</p>
                  </div>
                )}

                <button
                  type="submit"
                  disabled={loading}
                  className="btn-primary w-full justify-center py-3 rounded-xl text-base font-bold mt-2"
                >
                  {loading ? (
                    <span className="flex items-center gap-2">
                      <svg className="animate-spin w-4 h-4" viewBox="0 0 24 24" fill="none">
                        <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                        <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8v8z" />
                      </svg>
                      Verificando...
                    </span>
                  ) : 'Ingresar al panel'}
                </button>
              </form>
            </>
          ) : (
            <>
              <button
                onClick={() => { setMode('login'); setError('') }}
                className="flex items-center gap-1.5 text-sm text-[var(--color-ink-muted)] hover:text-[var(--color-ink)] mb-8 transition-colors"
              >
                <ArrowLeft size={16} /> Volver
              </button>

              <div className="mb-8">
                <h1 className="font-display text-3xl font-bold text-[var(--color-ink)] mb-1">Recuperar acceso</h1>
                <p className="text-sm text-[var(--color-ink-muted)]">Te enviaremos un enlace a tu correo</p>
              </div>

              <form onSubmit={handleResetPassword} className="space-y-5">
                <div>
                  <label className="block text-xs font-bold text-[var(--color-ink)] uppercase tracking-wide mb-2">Email</label>
                  <div className="relative">
                    <Mail size={15} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-[var(--color-ink-sub)]" />
                    <input
                      type="email" required value={email} onChange={e => setEmail(e.target.value)}
                      placeholder="tu@email.com" autoComplete="email"
                      className="input pl-10 py-3 rounded-xl"
                    />
                  </div>
                </div>

                {error && (
                  <div className="flex items-start gap-3 p-3.5 rounded-xl bg-[var(--color-error-bg)]">
                    <AlertCircle size={16} className="text-red-600 mt-0.5 shrink-0" />
                    <p className="text-xs font-medium text-[var(--color-error-text)]">{error}</p>
                  </div>
                )}

                <button
                  type="submit"
                  disabled={loading}
                  className="btn-primary w-full justify-center py-3 rounded-xl text-base font-bold"
                >
                  {loading ? 'Enviando...' : 'Enviar enlace de recuperación'}
                </button>
              </form>
            </>
          )}
        </div>
      </div>
    </div>
  )
}