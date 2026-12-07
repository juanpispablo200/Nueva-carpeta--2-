import { describe, it, expect } from 'vitest'
import { promoStatus, validatePromo, toLocalInput } from '../components/restaurant/promotions'

describe('Promociones — estado y validación de formularios', () => {
  const now = new Date('2026-12-07T15:00:00Z').getTime()

  it('marca como "apagada" una promoción inactiva aunque esté dentro de fechas', () => {
    expect(
      promoStatus(
        { is_active: false, starts_at: '2026-12-01T00:00:00Z', ends_at: '2026-12-31T00:00:00Z' },
        now
      )
    ).toBe('apagada')
  })

  it('marca como "programada" cuando aún no inicia', () => {
    expect(
      promoStatus(
        { is_active: true, starts_at: '2026-12-08T00:00:00Z', ends_at: '2026-12-20T00:00:00Z' },
        now
      )
    ).toBe('programada')
  })

  it('marca como "vigente" cuando está activa dentro del rango', () => {
    expect(
      promoStatus(
        { is_active: true, starts_at: '2026-12-07T00:00:00Z', ends_at: '2026-12-10T00:00:00Z' },
        now
      )
    ).toBe('vigente')
  })

  it('marca como "vencida" cuando la fecha de fin ya pasó', () => {
    expect(
      promoStatus(
        { is_active: true, starts_at: '2026-12-01T00:00:00Z', ends_at: '2026-12-07T14:59:59Z' },
        now
      )
    ).toBe('vencida')
  })

  it('valida reglas del formulario (título 3-60, entero 1-70%, fin > inicio)', () => {
    expect(validatePromo('2x1', 15, '2026-12-07T10:00', '2026-12-10T10:00')).toBeNull()
    expect(validatePromo('ab', 15, '2026-12-07T10:00', '2026-12-10T10:00')).toContain('3 y 60')
    expect(validatePromo('Promo válida', 0, '2026-12-07T10:00', '2026-12-10T10:00')).toContain('1 y 70')
    expect(validatePromo('Promo válida', 71, '2026-12-07T10:00', '2026-12-10T10:00')).toContain('1 y 70')
    expect(validatePromo('Promo válida', 12.5, '2026-12-07T10:00', '2026-12-10T10:00')).toContain('entero')
    expect(validatePromo('Promo válida', 20, '2026-12-10T10:00', '2026-12-07T10:00')).toContain('posterior')
  })

  it('formatea fechas para datetime-local con ceros a la izquierda', () => {
    const formatted = toLocalInput(new Date(2026, 0, 5, 9, 7))
    expect(formatted).toBe('2026-01-05T09:07')
  })
})
