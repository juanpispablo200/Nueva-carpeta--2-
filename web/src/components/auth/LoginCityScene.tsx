import { useEffect, useRef, useState } from 'react'

interface Props {
  parallax: { x: number; y: number }
  paused: boolean
  reducedMotion: boolean
  subtle?: boolean
}

const ROUTES = [
  {
    id: 'jagoo-r1',
    d: 'M 70 150 L 210 150 L 210 280 L 420 280 L 420 190 L 560 190',
    dur: '11s',
    delay: '0s',
    endX: 560,
    endY: 190,
  },
  {
    id: 'jagoo-r2',
    d: 'M 540 90 L 420 90 L 420 340 L 290 340 L 290 520 L 490 520',
    dur: '14s',
    delay: '1.5s',
    endX: 490,
    endY: 520,
  },
  {
    id: 'jagoo-r3',
    d: 'M 95 620 L 210 620 L 210 430 L 360 430 L 360 280 L 520 280',
    dur: '12.5s',
    delay: '3s',
    endX: 520,
    endY: 280,
  },
  {
    id: 'jagoo-r4',
    d: 'M 150 760 L 290 760 L 290 610 L 480 610 L 480 710 L 590 710',
    dur: '10.5s',
    delay: '2s',
    endX: 590,
    endY: 710,
  },
  {
    id: 'jagoo-r5',
    d: 'M 330 60 L 330 190 L 480 190 L 480 410 L 595 410',
    dur: '15.5s',
    delay: '0.8s',
    endX: 595,
    endY: 410,
  },
] as const

const RESTAURANT_PINS = [
  { x: 210, y: 150, delay: '0s' },
  { x: 420, y: 280, delay: '0.9s' },
  { x: 290, y: 520, delay: '1.7s' },
  { x: 480, y: 610, delay: '0.4s' },
  { x: 480, y: 190, delay: '1.3s' },
] as const

const DELIVERY_BADGE_SPOTS = [
  { left: '72%', top: '20%' },
  { left: '66%', top: '57%' },
  { left: '74%', top: '31%' },
  { left: '76%', top: '76%' },
] as const

export default function LoginCityScene({ parallax, paused, reducedMotion, subtle = false }: Props) {
  const svgRef = useRef<SVGSVGElement | null>(null)
  const [deliveredIdx, setDeliveredIdx] = useState(0)
  const [deliveredTick, setDeliveredTick] = useState(0)

  // Pausar/reanudar animaciones SVG SMIL cuando cambia visibilidad o reduced-motion
  useEffect(() => {
    const svg = svgRef.current
    if (!svg) return
    try {
      if (paused || reducedMotion) {
        svg.pauseAnimations()
      } else {
        svg.unpauseAnimations()
      }
    } catch {
      // Algunos navegadores antiguos no exponen pauseAnimations
    }
  }, [paused, reducedMotion])

  // Mostrar badge "Entregado ✓" en el pin de llegada periódicamente
  useEffect(() => {
    if (paused || reducedMotion || subtle) return
    const timer = window.setInterval(() => {
      setDeliveredIdx(i => (i + 1) % DELIVERY_BADGE_SPOTS.length)
      setDeliveredTick(t => t + 1)
    }, 4200)
    return () => window.clearInterval(timer)
  }, [paused, reducedMotion, subtle])

  const badgeSpot = DELIVERY_BADGE_SPOTS[deliveredIdx]

  return (
    <div
      aria-hidden="true"
      className={`pointer-events-none absolute inset-0 overflow-hidden ${subtle ? 'opacity-25' : 'opacity-100'}`}
    >
      {/* Degradado verde que respira lentamente */}
      <div
        className="absolute -inset-20 jagoo-breathe"
        style={{
          background:
            'radial-gradient(circle at 75% 22%, rgba(255,214,10,0.16), transparent 46%), radial-gradient(circle at 25% 82%, rgba(34,197,94,0.22), transparent 52%)',
        }}
      />

      {/* Escena SVG de ciudad con leve parallax al mouse */}
      <div
        className="absolute -inset-4 transition-transform duration-300 ease-out will-change-transform"
        style={{
          transform: reducedMotion
            ? 'none'
            : `translate3d(${parallax.x}px, ${parallax.y}px, 0)`,
        }}
      >
        <svg
          ref={svgRef}
          viewBox="0 0 640 860"
          preserveAspectRatio="xMidYMid slice"
          className="w-full h-full block"
        >
          <defs>
            <filter id="jagoo-glow" x="-60%" y="-60%" width="220%" height="220%">
              <feGaussianBlur stdDeviation="4" result="blur" />
              <feMerge>
                <feMergeNode in="blur" />
                <feMergeNode in="SourceGraphic" />
              </feMerge>
            </filter>
          </defs>

          {/* Bloques / manzanas sutiles */}
          <g fill="rgba(255,255,255,0.035)">
            <rect x="105" y="75" width="90" height="60" rx="8" />
            <rect x="225" y="75" width="90" height="60" rx="8" />
            <rect x="435" y="105" width="110" height="70" rx="8" />
            <rect x="225" y="165" width="180" height="100" rx="10" />
            <rect x="435" y="205" width="125" height="60" rx="8" />
            <rect x="85" y="300" width="110" height="115" rx="10" />
            <rect x="305" y="355" width="160" height="150" rx="10" />
            <rect x="495" y="355" width="95" height="140" rx="8" />
            <rect x="225" y="445" width="52" height="150" rx="8" />
            <rect x="305" y="535" width="160" height="60" rx="8" />
            <rect x="495" y="535" width="95" height="155" rx="10" />
            <rect x="105" y="635" width="170" height="105" rx="10" />
            <rect x="305" y="625" width="160" height="120" rx="10" />
          </g>

          {/* Cuadrícula de calles finas verde claro (opacidad 12%) */}
          <g stroke="rgba(167,243,208,0.13)" strokeWidth="1.2" fill="none">
            {[60, 150, 190, 280, 340, 430, 520, 610, 710, 790].map(y => (
              <line key={`h-${y}`} x1="0" y1={y} x2="640" y2={y} />
            ))}
            {[70, 150, 210, 290, 360, 420, 480, 560].map(x => (
              <line key={`v-${x}`} x1={x} y1="0" x2={x} y2="860" />
            ))}
            {/* Avenidas diagonales suaves */}
            <path d="M 0 240 L 640 80" stroke="rgba(167,243,208,0.09)" strokeWidth="1.6" />
            <path d="M 0 740 L 640 480" stroke="rgba(167,243,208,0.09)" strokeWidth="1.6" />
          </g>

          {/* 5 rutas punteadas amarillas que se dibujan solas + motos con rastro luminoso */}
          {ROUTES.map(route => (
            <g key={route.id}>
              {/* Base tenue de la ruta */}
              <path
                d={route.d}
                fill="none"
                stroke="rgba(255,214,10,0.14)"
                strokeWidth="2"
                strokeLinecap="round"
                strokeLinejoin="round"
              />
              {/* Trazo punteado animado */}
              <path
                id={route.id}
                d={route.d}
                fill="none"
                stroke="#FFD60A"
                strokeWidth="2.2"
                strokeLinecap="round"
                strokeLinejoin="round"
                className="jagoo-route-draw"
                style={{
                  animationDuration: route.dur,
                  animationDelay: route.delay,
                }}
              />

              {/* Punto de destino */}
              <circle cx={route.endX} cy={route.endY} r="4" fill="#22C55E" fillOpacity="0.9" />

              {/* Rastro luminoso detrás de la moto */}
              {!reducedMotion && (
                <circle r="7" fill="#FFD60A" fillOpacity="0.28" filter="url(#jagoo-glow)">
                  <animateMotion
                    dur={route.dur}
                    begin={route.delay}
                    repeatCount="indefinite"
                  >
                    <mpath href={`#${route.id}`} />
                  </animateMotion>
                </circle>
              )}

              {/* Moto/repartidor recorriendo la ruta en loop */}
              <g filter="url(#jagoo-glow)">
                <circle r="8.5" fill="#FFD60A" />
                <path
                  d="M-3.8 2h1.8l1.3-2.6h2.2l1.1 2.6h1.2M-2.7 2a1.3 1.3 0 1 0 0 .1M2.7 2a1.3 1.3 0 1 0 0 .1"
                  fill="none"
                  stroke="#0B4222"
                  strokeWidth="1.35"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                />
                {!reducedMotion && (
                  <animateMotion
                    dur={route.dur}
                    begin={route.delay}
                    repeatCount="indefinite"
                    rotate="auto"
                  >
                    <mpath href={`#${route.id}`} />
                  </animateMotion>
                )}
              </g>
            </g>
          ))}

          {/* Pines de restaurantes con efecto pulse */}
          {RESTAURANT_PINS.map((pin, idx) => (
            <g key={`pin-${idx}`} transform={`translate(${pin.x}, ${pin.y})`}>
              <circle
                r="7"
                fill="none"
                stroke="#FFD60A"
                strokeWidth="1.6"
                className="jagoo-pin-pulse"
                style={{ animationDelay: pin.delay }}
              />
              <circle r="4.5" fill="#FFD60A" />
              <circle r="2" fill="#0B4222" />
            </g>
          ))}
        </svg>

        {/* Mini badge "Entregado ✓" que sube y se desvanece al llegar */}
        {!subtle && !reducedMotion && deliveredTick > 0 && (
          <div
            key={`deliv-${deliveredTick}`}
            style={{ left: badgeSpot.left, top: badgeSpot.top }}
            className="absolute -translate-x-1/2 -translate-y-1/2 jagoo-delivered inline-flex items-center gap-1 rounded-full bg-emerald-500/95 text-[#062413] text-[11px] font-extrabold px-2.5 py-1 shadow-lg whitespace-nowrap"
          >
            <span>Entregado ✓</span>
          </div>
        )}
      </div>
    </div>
  )
}
