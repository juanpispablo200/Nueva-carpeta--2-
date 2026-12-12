import { describe, expect, it } from 'vitest'
import {
  MAX_PIN_ATTEMPTS,
  isValidPinFormat,
  remainingPinAttempts,
  sanitizePinInput,
} from '../utils/pinRules'
import { getTimeGreeting } from '../components/restaurant/BusinessCoverBanner'

describe('pinRules', () => {
  it('limita el máximo de intentos fallidos a 3', () => {
    expect(MAX_PIN_ATTEMPTS).toBe(3)
    expect(remainingPinAttempts(0)).toBe(3)
    expect(remainingPinAttempts(1)).toBe(2)
    expect(remainingPinAttempts(2)).toBe(1)
    expect(remainingPinAttempts(3)).toBe(0)
    expect(remainingPinAttempts(8)).toBe(0)
  })

  it('sanitiza entrada no numérica y recorta a 4 dígitos', () => {
    expect(sanitizePinInput('12a3b456')).toBe('1234')
    expect(sanitizePinInput(' 09-87 ')).toBe('0987')
    expect(sanitizePinInput('abcd')).toBe('')
  })

  it('valida formato estricto de 4 dígitos', () => {
    expect(isValidPinFormat('0042')).toBe(true)
    expect(isValidPinFormat('9999')).toBe(true)
    expect(isValidPinFormat('123')).toBe(false)
    expect(isValidPinFormat('12345')).toBe(false)
    expect(isValidPinFormat('12a4')).toBe(false)
  })
})

describe('getTimeGreeting', () => {
  it('devuelve saludo dinámico según la hora del día', () => {
    expect(getTimeGreeting(new Date(2026, 0, 1, 8, 30))).toBe('Buenos días')
    expect(getTimeGreeting(new Date(2026, 0, 1, 15, 0))).toBe('Buenas tardes')
    expect(getTimeGreeting(new Date(2026, 0, 1, 21, 0))).toBe('Buenas noches')
    expect(getTimeGreeting(new Date(2026, 0, 1, 2, 0))).toBe('Buenas noches')
  })
})
