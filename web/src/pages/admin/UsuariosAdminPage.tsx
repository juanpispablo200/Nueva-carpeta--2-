import { useState } from 'react'
import { ShieldCheck, Users } from 'lucide-react'
import UsersTable from '../../components/admin/UsersTable'
import CustomerAgeVerificationPanel from '../../components/admin/CustomerAgeVerificationPanel'

export default function UsuariosAdminPage() {
  const [tab, setTab] = useState<'users' | 'age'>('users')

  return (
    <div className="animate-in">
      <header className="mb-5 flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-[var(--color-ink-sub)] mb-1">Admin</p>
          <h1 className="font-display text-2xl font-bold text-[var(--color-ink)]">Usuarios</h1>
        </div>

        <div className="inline-flex rounded-xl bg-white border border-[var(--color-border)] p-1 shadow-sm">
          <button
            type="button"
            onClick={() => setTab('users')}
            className={`inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg text-xs font-bold transition-colors ${
              tab === 'users'
                ? 'bg-[#00AF57] text-white'
                : 'text-[var(--color-ink-muted)] hover:text-[var(--color-ink)]'
            }`}
          >
            <Users size={14} /> Todos los usuarios
          </button>
          <button
            type="button"
            onClick={() => setTab('age')}
            className={`inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg text-xs font-bold transition-colors ${
              tab === 'age'
                ? 'bg-[#00AF57] text-white'
                : 'text-[var(--color-ink-muted)] hover:text-[var(--color-ink)]'
            }`}
          >
            <ShieldCheck size={14} className={tab === 'age' ? 'text-[#FFD43B]' : ''} /> Verificación +18 (Licorerías)
          </button>
        </div>
      </header>

      {tab === 'users' ? <UsersTable /> : <CustomerAgeVerificationPanel />}
    </div>
  )
}
