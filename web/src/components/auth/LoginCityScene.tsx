import { useEffect, useRef } from 'react'

interface Props {
  parallax: { x: number; y: number }
  paused: boolean
  reducedMotion: boolean
}

const ROUTES = [
  {
    id: 'jagoo-r1',
    d: 'M 80 180 L 320 180 L 320 330 L 660 330 L 660 220 L 980 220 L 980 140 L 1320 140',
    dur: '18s',
    delay: '0s',
    endX: 1320,
    endY: 140,
  },
  {
    id: 'jagoo-r2',
    d: 'M 1360 280 L 1120 280 L 1120 480 L 820 480 L 820 620 L 520 620 L 520 760',
    dur: '21s',
    delay: '2s',
    endX: 520,
    endY: 760,
  },
  {
    id: 'jagoo-r3',
    d: 'M 120 680 L 380 680 L 380 510 L 720 510 L 720 330 L 1060 330 L 1060 440 L 1340 440',
    dur: '19s',
    delay: '3.5s',
    endX: 1340,
    endY: 440,
  },
  {
    id: 'jagoo-r4',
    d: 'M 240 820 L 560 820 L 560 660 L 920 660 L 920 780 L 1280 780',
    dur: '16s',
    delay: '1.2s',
    endX: 1280,
    endY: 780,
  },
  {
    id: 'jagoo-r5',
    d: 'M 540 80 L 540 240 L 860 240 L 860 420 L 1220 420 L 1220 640',
    dur: '20s',
    delay: '0.6s',
    endX: 1220,
    endY: 640,
  },
  {
    id: 'jagoo-r6',
    d: 'M 1180 840 L 1180 560 L 1380 560 L 1380 220 L 1040 220',
    dur: '17s',
    delay: '4.2s',
    endX: 1040,
    endY: 220,
  },
] as const

const RESTAURANT_PINS = [
  { x: 320, y: 180, delay: '0s' },
  { x: 660, y: 330, delay: '0.8s' },
  { x: 980, y: 220, delay: '1.5s' },
  { x: 1120, y: 480, delay: '0.4s' },
  { x: 520, y: 620, delay: '1.9s' },
  { x: 920, y: 660, delay: '1.1s' },
  { x: 1220, y: 420, delay: '2.2s' },
] as const

export default function LoginCityScene({ parallax, paused, reducedMotion }: Props) {
  const svgRef = useRef<SVGSVGElement | null>(null)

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
      // Fallback silencioso si el navegador no soporta pauseAnimations
    }
  }, [paused, reducedMotion])

  return (
    <div
      aria-hidden="true"
      className="pointer-events-none absolute inset-0 overflow-hidden bg-[#00AF57]"
    >
      {/* Degradado ambiental verde que respira suavemente en toda la pantalla */}
      <div
        className="absolute -inset-24 jagoo-breathe"
        style={{
          background:
            'radial-gradient(circle at 78% 22%, rgba(255,214,10,0.16), transparent 45%), radial-gradient(circle at 20% 78%, rgba(34,197,94,0.20), transparent 50%), radial-gradient(circle at 52% 48%, rgba(16,185,129,0.10), transparent 55%)',
        }}
      />

      {/* Escena SVG widescreen de ciudad con parallax suave al mouse */}
      <div
        className="absolute -inset-5 transition-transform duration-300 ease-out will-change-transform"
        style={{
          transform: reducedMotion
            ? 'none'
            : `translate3d(${parallax.x}px, ${parallax.y}px, 0)`,
        }}
      >
        <svg
          ref={svgRef}
          viewBox="0 0 1440 900"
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

          {/* Manzanas / bloques urbanos sutiles por toda la pantalla */}
          <g fill="rgba(255,255,255,0.032)">
            <rect x="110" y="95" width="180" height="70" rx="10" />
            <rect x="345" y="95" width="170" height="70" rx="10" />
            <rect x="570" y="100" width="210" height="115" rx="12" />
            <rect x="840" y="95" width="120" height="105" rx="10" />
            <rect x="1010" y="160" width="190" height="100" rx="10" />
            <rect x="1235" y="160" width="130" height="100" rx="10" />
            <rect x="110" y="210" width="185" height="105" rx="10" />
            <rect x="345" y="210" width="170" height="105" rx="10" />
            <rect x="685" y="260" width="155" height="145" rx="12" />
            <rect x="885" y="260" width="155" height="145" rx="12" />
            <rect x="1145" y="305" width="185" height="115" rx="10" />
            <rect x="145" y="355" width="210" height="135" rx="12" />
            <rect x="405" y="355" width="235" height="135" rx="12" />
            <rect x="745" y="505" width="160" height="130" rx="10" />
            <rect x="945" y="505" width="155" height="130" rx="10" />
            <rect x="1205" y="465" width="155" height="150" rx="10" />
            <rect x="145" y="535" width="210" height="125" rx="10" />
            <rect x="405" y="535" width="100" height="125" rx="10" />
            <rect x="545" y="645" width="250" height="145" rx="12" />
            <rect x="945" y="685" width="210" height="80" rx="10" />
            <rect x="1205" y="665" width="160" height="100" rx="10" />
          </g>

          {/* Cuadrícula de calles finas verde claro (opacidad 12%) */}
          <g stroke="rgba(167,243,208,0.12)" strokeWidth="1.2" fill="none">
            {[80, 180, 280, 330, 440, 510, 620, 680, 780, 840].map(y => (
              <line key={`h-${y}`} x1="0" y1={y} x2="1440" y2={y} />
            ))}
            {[120, 240, 380, 520, 660, 820, 980, 1120, 1280, 1380].map(x => (
              <line key={`v-${x}`} x1={x} y1="0" x2={x} y2="900" />
            ))}
            {/* Avenidas diagonales suaves */}
            <path d="M 0 260 L 1440 60" stroke="rgba(167,243,208,0.08)" strokeWidth="1.6" />
            <path d="M 0 780 L 1440 420" stroke="rgba(167,243,208,0.08)" strokeWidth="1.6" />
          </g>

          {/* 6 rutas punteadas amarillas + motos con rastro luminoso en toda la pantalla */}
          {ROUTES.map(route => (
            <g key={route.id}>
              <path
                d={route.d}
                fill="none"
                stroke="rgba(255,214,10,0.14)"
                strokeWidth="2"
                strokeLinecap="round"
                strokeLinejoin="round"
              />
              <path
                id={route.id}
                d={route.d}
                fill="none"
                stroke="#FFD60A"
                strokeWidth="2.3"
                strokeLinecap="round"
                strokeLinejoin="round"
                className="jagoo-route-draw"
                style={{
                  animationDuration: route.dur,
                  animationDelay: route.delay,
                }}
              />

              {/* Punto de destino */}
              <circle cx={route.endX} cy={route.endY} r="4.2" fill="#22C55E" fillOpacity="0.9" />

              {/* Rastro luminoso detrás de la moto */}
              {!reducedMotion && (
                <circle r="8" fill="#FFD60A" fillOpacity="0.28" filter="url(#jagoo-glow)">
                  <animateMotion
                    dur={route.dur}
                    begin={route.delay}
                    repeatCount="indefinite"
                  >
                    <mpath href={`#${route.id}`} />
                  </animateMotion>
                </circle>
              )}

              {/* Moto recorriendo la ruta en loop */}
              <g filter="url(#jagoo-glow)">
                <circle r="9" fill="#FFD60A" />
                <path
                  d="M-4 2.1h1.9l1.4-2.7h2.3l1.1 2.7h1.3M-2.8 2.1a1.35 1.35 0 1 0 0 .1M2.8 2.1a1.35 1.35 0 1 0 0 .1"
                  fill="none"
                  stroke="#008A44"
                  strokeWidth="1.4"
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
                r="7.5"
                fill="none"
                stroke="#FFD60A"
                strokeWidth="1.6"
                className="jagoo-pin-pulse"
                style={{ animationDelay: pin.delay }}
              />
              <circle r="4.5" fill="#FFD60A" />
              <circle r="2" fill="#008A44" />
            </g>
          ))}
        </svg>
      </div>
    </div>
  )
}
