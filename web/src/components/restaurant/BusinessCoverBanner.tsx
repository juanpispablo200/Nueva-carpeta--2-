import { Camera, Store } from 'lucide-react'
import type { Restaurant } from '../../lib/types'

export function getTimeGreeting(date = new Date()): string {
  const hour = date.getHours()
  if (hour >= 5 && hour < 12) return 'Buenos días'
  if (hour >= 12 && hour < 19) return 'Buenas tardes'
  return 'Buenas noches'
}

interface Props {
  restaurant: Restaurant | null
  businessName: string
  scheduleStatus: { isOpen: boolean; label: string }
  togglingOpen?: boolean
  onToggleOpen: () => void
  onEditBusiness?: () => void
}

export default function BusinessCoverBanner({
  restaurant,
  businessName,
  scheduleStatus,
  togglingOpen = false,
  onToggleOpen,
  onEditBusiness,
}: Props) {
  const greeting = getTimeGreeting()
  const hasCover = Boolean(restaurant?.cover_url?.trim())
  const hasLogo = Boolean(restaurant?.logo_url?.trim())

  return (
    <section
      aria-label="Portada del negocio"
      className="relative w-full h-48 sm:h-[212px] rounded-2xl overflow-hidden shadow-[0_2px_12px_rgba(0,0,0,0.06)] bg-gradient-to-br from-[#0F1A14] via-[#10291B] to-[#0B3820]"
    >
      {hasCover && (
        <img
          src={restaurant!.cover_url}
          alt={`Portada de ${businessName}`}
          className="absolute inset-0 w-full h-full object-cover"
        />
      )}

      {/* Degradado negro inferior para garantizar contraste WCAG AA+ en todo texto */}
      <div
        aria-hidden
        className="absolute inset-0 bg-gradient-to-t from-[#0F1A14]/95 via-[#0F1A14]/55 to-black/25"
      />

      {/* Botón superior derecho: Cambiar portada y logo */}
      {onEditBusiness && (
        <button
          type="button"
          onClick={onEditBusiness}
          className="absolute top-3 right-3 z-10 inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-white/95 hover:bg-white text-[#0F1A14] text-xs font-bold shadow-[0_2px_12px_rgba(0,0,0,0.16)] transition"
        >
          <Camera size={13} className="text-[#00B05A]" />
          <span>Cambiar portada</span>
        </button>
      )}

      {/* Contenido inferior superpuesto: logo circular + saludo + chip con interruptor */}
      <div className="relative z-10 h-full flex flex-col justify-end p-4 sm:p-6">
        <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
          <div className="flex items-center gap-4 min-w-0">
            <div className="w-16 h-16 sm:w-[72px] sm:h-[72px] rounded-full bg-white p-1 shadow-lg shrink-0 overflow-hidden flex items-center justify-center ring-2 ring-white/80">
              {hasLogo ? (
                <img
                  src={restaurant!.logo_url}
                  alt={`Logo de ${businessName}`}
                  className="w-full h-full object-cover rounded-full"
                />
              ) : (
                <div className="w-full h-full rounded-full bg-[#0F1A14] text-[#FFD600] flex items-center justify-center font-display font-extrabold text-xl">
                  {businessName.trim().slice(0, 1).toUpperCase() || <Store size={24} />}
                </div>
              )}
            </div>

            <div className="min-w-0">
              <p className="text-xs font-semibold uppercase tracking-wider text-white/80">
                Panel de comercio
              </p>
              <h2 className="font-display text-xl sm:text-2xl font-extrabold text-white truncate">
                ¡{greeting}, {businessName}!
              </h2>
            </div>
          </div>

          <button
            type="button"
            role="switch"
            aria-checked={scheduleStatus.isOpen}
            disabled={togglingOpen}
            onClick={onToggleOpen}
            className={`inline-flex items-center gap-2.5 px-4 py-2 rounded-full text-xs font-bold transition shadow-md shrink-0 ${
              scheduleStatus.isOpen
                ? 'bg-white text-[#0F1A14] hover:bg-white/95'
                : 'bg-[#0F1A14]/90 text-white border border-white/25 hover:bg-[#0F1A14]'
            }`}
          >
            <span
              className={`w-2.5 h-2.5 rounded-full ${
                scheduleStatus.isOpen ? 'bg-[#00B05A]' : 'bg-red-500'
              }`}
            />
            <span>{scheduleStatus.label}</span>
            <span
              className={`relative inline-flex w-9 h-5 rounded-full transition-colors ${
                scheduleStatus.isOpen ? 'bg-[#00B05A]' : 'bg-neutral-600'
              }`}
            >
              <span
                className={`absolute top-0.5 left-0.5 w-4 h-4 rounded-full bg-white transition-transform ${
                  scheduleStatus.isOpen ? 'translate-x-4' : ''
                }`}
              />
            </span>
          </button>
        </div>
      </div>
    </section>
  )
}
