import { describe, it, expect } from 'vitest'
import { STATUS_LABEL, STATUS_COLOR, BUSINESS_TYPES, type OrderStatus } from '../lib/types'

/**
 * Replica exacta de la fórmula económica de public.create_order para verificar
 * totales, descuentos por promoción, envío por distancia y reparto negocio/driver/plataforma.
 */
function calculateOrderEconomics(params: {
  items: { unitPrice: number; quantity: number }[]
  promoPercent: number
  couponDiscount: number
  distanceKm: number
  baseFee?: number
  perKmFee?: number
  pctNegocio: number
}) {
  const round2 = (n: number) => Math.round(n * 100) / 100
  const subtotal = round2(params.items.reduce((acc, i) => acc + i.unitPrice * i.quantity, 0))
  const deliveryFee = round2((params.baseFee ?? 1.5) + Math.max(params.distanceKm, 0) * (params.perKmFee ?? 0.5))
  const promoDiscount = params.promoPercent > 0 ? round2((subtotal * params.promoPercent) / 100) : 0
  const driverAmount = deliveryFee // 100% del envío va al repartidor
  const businessAmount = round2(((subtotal - promoDiscount) * params.pctNegocio) / 100)
  const maxSafeCoupon = Math.max(round2(subtotal - promoDiscount + deliveryFee - businessAmount - driverAmount), 0)
  const effectiveCoupon = Math.min(Math.max(params.couponDiscount, 0), maxSafeCoupon)
  const total = round2(Math.max(subtotal - promoDiscount + deliveryFee - effectiveCoupon, 0))
  const platformAmount = round2(Math.max(total - businessAmount - driverAmount, 0))
  return { subtotal, deliveryFee, promoDiscount, effectiveCoupon, total, businessAmount, driverAmount, platformAmount }
}

const VALID_TRANSITIONS: Record<OrderStatus, OrderStatus[]> = {
  pending: ['accepted', 'preparing', 'cancelled'],
  accepted: ['preparing', 'ready', 'picked_up', 'cancelled'],
  preparing: ['ready', 'picked_up', 'cancelled'],
  ready: ['picked_up', 'cancelled'],
  picked_up: ['on_the_way', 'delivered'],
  on_the_way: ['delivered'],
  delivered: [],
  cancelled: [],
}

describe('Lógica del carrito, promociones, reparto % y estados del pedido', () => {
  it('calcula subtotal, envío por distancia ($1.50 + $0.50/km) y reparto 100% envío al driver', () => {
    const r = calculateOrderEconomics({
      items: [
        { unitPrice: 8.5, quantity: 2 },
        { unitPrice: 3.0, quantity: 1 },
      ],
      promoPercent: 10,
      couponDiscount: 0,
      distanceKm: 3, // $1.50 + 3 * $0.50 = $3.00
      pctNegocio: 85,
    })
    expect(r.subtotal).toBe(20.0)
    expect(r.promoDiscount).toBe(2.0)
    expect(r.deliveryFee).toBe(3.0)
    expect(r.total).toBe(21.0)
    expect(r.driverAmount).toBe(3.0)
    expect(r.businessAmount).toBe(15.3)
    expect(r.platformAmount).toBe(2.7)
    expect(Math.round((r.businessAmount + r.driverAmount + r.platformAmount) * 100) / 100).toBe(r.total)
  })

  it('protege el margen de negocio y repartidor si un cupón excede la comisión de plataforma', () => {
    const r = calculateOrderEconomics({
      items: [{ unitPrice: 10, quantity: 1 }],
      promoPercent: 0,
      couponDiscount: 5.0, // excede el 15% ($1.50) de plataforma
      distanceKm: 1, // $2.00 envío
      pctNegocio: 85,
    })
    expect(r.effectiveCoupon).toBe(1.5)
    expect(r.businessAmount).toBe(8.5)
    expect(r.driverAmount).toBe(2.0)
    expect(r.platformAmount).toBe(0)
    expect(r.total).toBe(10.5)
  })

  it('cubre los 8 estados de pedido con etiqueta en español y estilos definidos', () => {
    const statuses: OrderStatus[] = [
      'pending', 'accepted', 'preparing', 'ready', 'picked_up', 'on_the_way', 'delivered', 'cancelled',
    ]
    for (const s of statuses) {
      expect(STATUS_LABEL[s]).toBeTruthy()
      expect(STATUS_COLOR[s]).toContain('bg-')
    }
    expect(VALID_TRANSITIONS.delivered).toEqual([])
    expect(VALID_TRANSITIONS.cancelled).toEqual([])
    expect(VALID_TRANSITIONS.on_the_way).toContain('delivered')
    expect(BUSINESS_TYPES.map(b => b.key)).toEqual(['restaurante', 'tienda', 'farmacia', 'licoreria'])
  })
})
