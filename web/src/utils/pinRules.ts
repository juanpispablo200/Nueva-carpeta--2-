export const MAX_PIN_ATTEMPTS = 3

export function sanitizePinInput(raw: string): string {
  return raw.replace(/\D/g, '').slice(0, 4)
}

export function isValidPinFormat(pin: string): boolean {
  return /^[0-9]{4}$/.test(pin)
}

export function remainingPinAttempts(failedAttempts: number): number {
  return Math.max(0, MAX_PIN_ATTEMPTS - Math.max(0, failedAttempts))
}
