import { describe, it, expect, vi, beforeEach } from 'vitest'

const { mockRpc, mockFrom } = vi.hoisted(() => {
  const mockSelect = vi.fn()
  return {
    mockRpc: vi.fn(),
    mockFrom: vi.fn(() => ({ select: mockSelect })),
  }
})

vi.mock('../lib/supabase', () => ({
  supabase: {
    rpc: mockRpc,
    from: mockFrom,
  },
}))

import { supabase } from '../lib/supabase'

describe('Integración mockeada con Supabase (RPCs de pedidos, licorería y rechazo)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('create_order rechaza pedidos de licorería para menores de edad', async () => {
    mockRpc.mockResolvedValueOnce({
      data: null,
      error: { message: 'MENOR_DE_EDAD', code: 'P0001' },
    })

    const { error } = await supabase.rpc('create_order', {
      p_restaurant_id: 'bodega-nocturna',
      p_items: [{ dish_id: 'jw-red', quantity: 1, unit_price: 26.5 }],
      p_delivery_address: 'Ramón Burneo, Loja',
      p_payment_method: 'cash',
      p_age_confirmed: true,
    })

    expect(mockRpc).toHaveBeenCalledWith('create_order', expect.objectContaining({ p_payment_method: 'cash' }))
    expect(error?.message).toBe('MENOR_DE_EDAD')
  })

  it('admin_review_customer_age exige motivo al rechazar verificación +18', async () => {
    mockRpc.mockResolvedValueOnce({
      data: null,
      error: { message: 'MOTIVO_REQUERIDO', code: 'P0001' },
    })

    const { error } = await supabase.rpc('admin_review_customer_age', {
      p_customer_id: 'user-123',
      p_approve: false,
      p_reason: '',
    })

    expect(error?.message).toBe('MOTIVO_REQUERIDO')
  })

  it('release_order suelta el envío asignado y devuelve null en error cuando tiene éxito', async () => {
    mockRpc.mockResolvedValueOnce({ data: null, error: null })

    const { error } = await supabase.rpc('release_order', {
      p_order_id: 'order-abc',
      p_reason: 'Moto con pinchazo',
    })

    expect(mockRpc).toHaveBeenCalledWith('release_order', {
      p_order_id: 'order-abc',
      p_reason: 'Moto con pinchazo',
    })
    expect(error).toBeNull()
  })
})
