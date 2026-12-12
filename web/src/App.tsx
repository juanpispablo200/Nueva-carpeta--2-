import { lazy, Suspense, useEffect } from 'react'
import { Routes, Route, Navigate, useNavigate } from 'react-router-dom'
import { isConfigured, supabase } from './lib/supabase'
import LoginPage from './pages/LoginPage'
import AccessDeniedPage from './pages/AccessDeniedPage'
import RequireRole from './components/RequireRole'
import { ToastProvider } from './components/common/ToastContext'

// Páginas cargadas bajo demanda para mantener el bundle inicial ligero
const AdminLayout             = lazy(() => import('./pages/admin/AdminLayout'))
const ResumenPage             = lazy(() => import('./pages/admin/ResumenPage'))
const PedidosAdminPage        = lazy(() => import('./pages/admin/PedidosAdminPage'))
const RepartidoresPage        = lazy(() => import('./pages/admin/RepartidoresPage'))
const RestaurantesAdminPage   = lazy(() => import('./pages/admin/RestaurantesAdminPage'))
const UsuariosAdminPage       = lazy(() => import('./pages/admin/UsuariosAdminPage'))
const ReportesAdminPage       = lazy(() => import('./pages/admin/ReportesAdminPage'))
const AjustesPage             = lazy(() => import('./pages/admin/AjustesPage'))
const AuditLogPage            = lazy(() => import('./pages/admin/AuditLogPage'))
const CalificacionesPage      = lazy(() => import('./pages/admin/CalificacionesPage'))
const PagosAdminPage          = lazy(() => import('./pages/admin/PagosAdminPage'))
const FinanzasPage            = lazy(() => import('./pages/admin/FinanzasPage'))
const PromocionesAdminPage    = lazy(() => import('./pages/admin/PromocionesAdminPage'))
const RestaurantHomePage      = lazy(() => import('./pages/restaurant/RestaurantHomePage'))
const PrivacyPolicyPage       = lazy(() => import('./pages/PrivacyPolicyPage'))
const DeleteAccountPage       = lazy(() => import('./pages/DeleteAccountPage'))
const TermsPage               = lazy(() => import('./pages/TermsPage'))
const ResetPasswordPage       = lazy(() => import('./pages/ResetPasswordPage'))
const EmailConfirmedPage      = lazy(() => import('./pages/EmailConfirmedPage'))

function PageFallback() {
  return (
    <div className="min-h-screen bg-[var(--color-bg)] flex items-center justify-center p-6">
      <div className="skeleton w-48 h-8" />
    </div>
  )
}

function SetupRequired() {
  return (
    <div className="min-h-screen bg-[var(--color-bg)] flex items-center justify-center px-4">
      <div className="card p-8 w-full max-w-lg text-center">
        <div className="text-5xl mb-4">⚙️</div>
        <h1 className="font-display text-xl font-bold text-[var(--color-ink)] mb-3">
          Configuración requerida
        </h1>
        <p className="text-[var(--color-ink-muted)] text-sm mb-5">
          Las claves de Supabase no están configuradas. Edita{' '}
          <code className="bg-[var(--color-bg)] px-1.5 py-0.5 rounded-[var(--radius-md)] text-[var(--color-brand-700)] font-mono text-xs">
            web/.env
          </code>{' '}
          y agrega tus claves:
        </p>
        <pre className="bg-[var(--color-bg)] rounded-[var(--radius-lg)] p-4 text-left text-xs text-[var(--color-ink)] mb-5">
{`VITE_SUPABASE_URL=https://TUPROYECTO.supabase.co
VITE_SUPABASE_ANON_KEY=eyJ...`}
        </pre>
        <p className="text-xs text-[var(--color-ink-sub)]">
          Encuéntralas en{' '}
          <a href="https://supabase.com" target="_blank" rel="noopener noreferrer"
            className="text-[var(--color-brand-700)] underline">
            supabase.com
          </a>{' '}
          → tu proyecto → Settings → API.
          <br />Luego reinicia con <code className="font-mono">npm run dev</code>.
        </p>
      </div>
    </div>
  )
}

export default function App() {
  const navigate = useNavigate()

  useEffect(() => {
    // Escuchar cambios de autenticación globalmente
    const { data: { subscription } } = supabase.auth.onAuthStateChange((event) => {
      if (event === 'SIGNED_OUT') {
        // Cerrar todos los canales Realtime
        supabase.removeAllChannels()
        const wasAdmin = window.location.pathname.startsWith('/admin')
        navigate(wasAdmin ? '/admin/login' : '/negocio/login', { replace: true })
      }
    })

    return () => subscription.unsubscribe()
  }, [navigate])

  if (!isConfigured) return <SetupRequired />

  return (
    <ToastProvider>
      <Suspense fallback={<PageFallback />}>
        <Routes>
          <Route path="/" element={<Navigate to="/negocio/login" replace />} />
          <Route path="/login" element={<Navigate to="/negocio/login" replace />} />
          <Route path="/negocio/login" element={<LoginPage portal="negocio" />} />
          <Route path="/locales/login" element={<LoginPage portal="negocio" />} />
          <Route path="/portal-negocios/login" element={<Navigate to="/negocio/login" replace />} />
          <Route path="/admin/login" element={<LoginPage portal="admin" />} />

          <Route
            path="/admin"
            element={
              <RequireRole allowedRoles={['admin']}>
                <AdminLayout />
              </RequireRole>
            }
          >
            <Route index element={<ResumenPage />} />
            <Route path="pedidos" element={<PedidosAdminPage />} />
            <Route path="pagos"            element={<PagosAdminPage />} />
            <Route path="finanzas"         element={<FinanzasPage />} />
            <Route path="repartidores"    element={<RepartidoresPage />} />
            <Route path="restaurantes"    element={<RestaurantesAdminPage />} />
            <Route path="calificaciones"  element={<CalificacionesPage />} />
            <Route path="promociones"      element={<PromocionesAdminPage />} />
            <Route path="usuarios" element={<UsuariosAdminPage />} />
            <Route path="reportes" element={<ReportesAdminPage />} />
            <Route path="ajustes" element={<AjustesPage />} />
            <Route path="auditoria" element={<AuditLogPage />} />
          </Route>

          <Route
            path="/restaurant/menu"
            element={
              <RequireRole allowedRoles={['restaurant']}>
                <RestaurantHomePage />
              </RequireRole>
            }
          />
          <Route
            path="/restaurant/promociones"
            element={
              <RequireRole allowedRoles={['restaurant']}>
                <RestaurantHomePage />
              </RequireRole>
            }
          />
          <Route
            path="/restaurant/historial"
            element={
              <RequireRole allowedRoles={['restaurant']}>
                <RestaurantHomePage />
              </RequireRole>
            }
          />
          <Route
            path="/restaurant/negocio"
            element={
              <RequireRole allowedRoles={['restaurant']}>
                <RestaurantHomePage />
              </RequireRole>
            }
          />

          <Route
            path="/restaurant"
            element={
              <RequireRole allowedRoles={['restaurant']}>
                <RestaurantHomePage />
              </RequireRole>
            }
          />

          <Route path="/acceso-denegado" element={<AccessDeniedPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/email-confirmado" element={<EmailConfirmedPage />} />
          <Route path="/privacy" element={<PrivacyPolicyPage />} />
          <Route path="/privacidad" element={<Navigate to="/privacy" replace />} />
          <Route path="/delete-account" element={<DeleteAccountPage />} />
          <Route path="/terms" element={<TermsPage />} />
          <Route path="/terminos" element={<Navigate to="/terms" replace />} />
          <Route path="*" element={<Navigate to="/login" replace />} />
        </Routes>
      </Suspense>
    </ToastProvider>
  )
}
