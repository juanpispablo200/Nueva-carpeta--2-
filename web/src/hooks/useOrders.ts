import { useEffect, useState, useCallback, useRef } from 'react'
import { supabase } from '../lib/supabase'
import type { Order, OrderStatus, PinVerificationResult } from '../lib/types'

const MAX_RECENT_ORDERS = 150
const REALTIME_DEBOUNCE_MS = 250

/**
 * useOrders — carga los pedidos de un negocio (máx. 150 recientes) y los mantiene
 * actualizados en tiempo real con debounce para evitar ráfagas bajo carga.
 */
export function useOrders(restaurantId: string | null) {
  const [orders,  setOrders]  = useState<Order[]>([])
  const [loading, setLoading] = useState(true)
  const [error,   setError]   = useState<string | null>(null)
  const prevPendingCount = useRef(0)
  const realtimeTimer = useRef<ReturnType<typeof setTimeout> | null>(null)

  const fetchOrders = useCallback(async (silent = false) => {
    if (!restaurantId) return
    if (!silent) setLoading(true)
    setError(null)
    try {
      const { data, error: err } = await supabase
        .from('orders')
        .select(`
          *,
          items:order_items(*)
        `)
        .eq('restaurant_id', restaurantId)
        .order('created_at', { ascending: false })
        .limit(MAX_RECENT_ORDERS)

      if (err) throw err
      const newOrders = (data as Order[]) ?? []
      setOrders(newOrders)
      prevPendingCount.current = newOrders.filter(o => o.status === 'pending').length
    } catch (e: unknown) {
      setError(e instanceof Error ? e.message : 'Error cargando pedidos')
    } finally {
      setLoading(false)
    }
  }, [restaurantId])

  useEffect(() => {
    if (!restaurantId) return
    fetchOrders()

    const channel = supabase
      .channel(`orders-restaurant-${restaurantId}`)
      .on(
        'postgres_changes',
        {
          event:  '*',
          schema: 'public',
          table:  'orders',
          filter: `restaurant_id=eq.${restaurantId}`,
        },
        (payload) => {
          if (payload.eventType === 'INSERT') {
            const newOrder = payload.new as Order
            if (newOrder.status === 'pending') {
              try {
                const audio = new Audio('/sounds/notification.wav')
                audio.play().catch(() => {})
              } catch { /* Ignorar si el navegador bloquea autoplay */ }
            }
          }
          if (realtimeTimer.current) clearTimeout(realtimeTimer.current)
          realtimeTimer.current = setTimeout(() => fetchOrders(true), REALTIME_DEBOUNCE_MS)
        }
      )
      .subscribe()

    return () => {
      if (realtimeTimer.current) clearTimeout(realtimeTimer.current)
      channel.unsubscribe()
      supabase.removeChannel(channel)
    }
  }, [restaurantId, fetchOrders])

  const updateStatus = useCallback(async (orderId: string, newStatus: OrderStatus) => {
    const { error: err } = await supabase
      .from('orders')
      .update({ status: newStatus })
      .eq('id', orderId)

    if (err) throw err
    setOrders(prev =>
      prev.map(o => o.id === orderId ? { ...o, status: newStatus } : o)
    )
  }, [])

  const verifyPickupPin = useCallback(async (orderId: string, pin: string): Promise<PinVerificationResult> => {
    const clean = pin.replace(/\D/g, '').slice(0, 4)
    if (clean.length !== 4) {
      return { ok: false, error: 'Ingresa los 4 dígitos del PIN del repartidor.' }
    }
    const { data, error: err } = await supabase.rpc('verify_order_pickup_pin', {
      p_order_id: orderId,
      p_pin: clean,
    })
    if (err) {
      return { ok: false, error: err.message || 'No se pudo validar el PIN.' }
    }
    const res = (data ?? { ok: false, error: 'Respuesta vacía del servidor.' }) as PinVerificationResult
    if (res.ok) {
      const nowIso = new Date().toISOString()
      setOrders(prev =>
        prev.map(o =>
          o.id === orderId
            ? { ...o, status: (res.status ?? 'picked_up') as OrderStatus, pickup_pin_verified_at: nowIso }
            : o
        )
      )
    } else if (res.locked) {
      setOrders(prev =>
        prev.map(o => o.id === orderId ? { ...o, pickup_pin_locked: true } : o)
      )
    }
    return res
  }, [])

  return { orders, loading, error, updateStatus, verifyPickupPin, refetch: fetchOrders }
}
