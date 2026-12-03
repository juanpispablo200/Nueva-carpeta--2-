/**
 * Email de contacto/soporte mostrado en las páginas públicas.
 * Configúralo con VITE_SUPPORT_EMAIL (ver .env.example).
 */
export const SUPPORT_EMAIL: string =
  (import.meta.env.VITE_SUPPORT_EMAIL as string | undefined)?.trim() || 'jagoosoporte@gmail.com'
