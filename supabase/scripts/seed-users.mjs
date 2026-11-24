/**
 * Script seguro para crear usuarios demo reales en Supabase Auth + public.profiles:
 *   - 3 repartidores activos y en línea (con vehicle_type y plate)
 *   - 4 dueños de negocio vinculados a r1, t1, f1, l1 (restaurante, tienda, farmacia, licoreria)
 *
 * NO guarda contraseñas en el repositorio. Lee:
 *   SUPABASE_URL
 *   SUPABASE_SERVICE_ROLE_KEY
 *   SEED_PASSWORD (opcional; si no se define, genera una contraseña aleatoria segura por cuenta)
 *
 * Uso (PowerShell):
 *   $env:SUPABASE_URL="https://TU-PROYECTO.supabase.co"
 *   $env:SUPABASE_SERVICE_ROLE_KEY="eyJ..."
 *   node supabase/scripts/seed-users.mjs
 */

import crypto from 'node:crypto'

const SUPABASE_URL = (process.env.SUPABASE_URL || '').replace(/\/+$/, '')
const SERVICE_KEY  = process.env.SUPABASE_SERVICE_ROLE_KEY || ''
const SHARED_PASS  = process.env.SEED_PASSWORD || ''

if (!SUPABASE_URL || !SERVICE_KEY) {
  console.error('ERROR: Define SUPABASE_URL y SUPABASE_SERVICE_ROLE_KEY en tu entorno antes de ejecutar.')
  process.exit(1)
}

const headers = {
  apikey: SERVICE_KEY,
  Authorization: `Bearer ${SERVICE_KEY}`,
  'Content-Type': 'application/json',
}

async function api(path, options = {}) {
  const res = await fetch(`${SUPABASE_URL}${path}`, {
    ...options,
    headers: { ...headers, ...(options.headers || {}) },
  })
  const text = await res.text()
  let body = null
  try { body = text ? JSON.parse(text) : null } catch { body = text }
  return { ok: res.ok, status: res.status, body }
}

async function findUserByEmail(email) {
  const { ok, body } = await api('/auth/v1/admin/users?page=1&per_page=1000')
  if (!ok || !body?.users) return null
  return body.users.find(u => (u.email || '').toLowerCase() === email.toLowerCase()) || null
}

async function ensureAuthUser({ email, full_name, phone }) {
  const password = SHARED_PASS || crypto.randomBytes(12).toString('base64url')
  const created = await api('/auth/v1/admin/users', {
    method: 'POST',
    body: JSON.stringify({
      email,
      password,
      email_confirm: true,
      user_metadata: { full_name, phone },
    }),
  })

  if (created.ok && created.body?.id) {
    return { id: created.body.id, password, existed: false }
  }

  const existing = await findUserByEmail(email)
  if (existing?.id) {
    return { id: existing.id, password: '(existente, sin cambios)', existed: true }
  }

  throw new Error(`No se pudo crear ni localizar ${email}: ${JSON.stringify(created.body)}`)
}

async function upsertProfile(id, fields) {
  const { ok, body } = await api(`/rest/v1/profiles?id=eq.${encodeURIComponent(id)}`, {
    method: 'PATCH',
    headers: { Prefer: 'return=representation' },
    body: JSON.stringify(fields),
  })
  if (!ok) {
    throw new Error(`Error actualizando profile ${id}: ${JSON.stringify(body)}`)
  }
}

async function linkRestaurantOwner(restaurantId, ownerId) {
  const { ok, body } = await api(`/rest/v1/restaurants?id=eq.${encodeURIComponent(restaurantId)}`, {
    method: 'PATCH',
    headers: { Prefer: 'return=representation' },
    body: JSON.stringify({ owner_id: ownerId }),
  })
  if (!ok) {
    throw new Error(`Error vinculando negocio ${restaurantId}: ${JSON.stringify(body)}`)
  }
  return Array.isArray(body) ? body.length : 0
}

const DRIVERS = [
  {
    email: 'repartidor1@jagoo.app',
    full_name: 'Carlos Mendoza',
    phone: '0991112233',
    vehicle_type: 'moto',
    plate: 'JAG-101',
  },
  {
    email: 'repartidor2@jagoo.app',
    full_name: 'Andrea Viteri',
    phone: '0992223344',
    vehicle_type: 'moto',
    plate: 'JAG-202',
  },
  {
    email: 'repartidor3@jagoo.app',
    full_name: 'Luis Paredes',
    phone: '0993334455',
    vehicle_type: 'carro',
    plate: 'PBA-3030',
  },
]

const OWNERS = [
  { email: 'restaurante@jagoo.app', full_name: 'Dueño Burger King',      phone: '0994440001', restaurantId: 'r1' },
  { email: 'tienda@jagoo.app',      full_name: 'Dueño Mini Market',      phone: '0994440002', restaurantId: 't1' },
  { email: 'farmacia@jagoo.app',    full_name: 'Dueño Farmacia Salud',   phone: '0994440003', restaurantId: 'f1' },
  { email: 'licoreria@jagoo.app',   full_name: 'Dueño Licorería Roble',  phone: '0994440004', restaurantId: 'l1' },
]

async function main() {
  console.log('Creando / actualizando repartidores...')
  const summary = []

  for (const d of DRIVERS) {
    const user = await ensureAuthUser(d)
    await upsertProfile(user.id, {
      full_name: d.full_name,
      phone: d.phone,
      role: 'repartidor',
      is_active: true,
      is_available: true,
      vehicle_type: d.vehicle_type,
      plate: d.plate,
    })
    summary.push({ tipo: `Repartidor (${d.vehicle_type})`, email: d.email, clave: user.password, detalle: d.plate })
  }

  console.log('Creando / vinculando dueños de negocios...')
  for (const o of OWNERS) {
    const user = await ensureAuthUser(o)
    await upsertProfile(user.id, {
      full_name: o.full_name,
      phone: o.phone,
      role: 'restaurant',
      is_active: true,
    })
    const linked = await linkRestaurantOwner(o.restaurantId, user.id)
    summary.push({
      tipo: 'Negocio',
      email: o.email,
      clave: user.password,
      detalle: linked > 0 ? `vinculado a ${o.restaurantId}` : `pendiente: ejecuta 06_catalogo_demo.sql para ${o.restaurantId}`,
    })
  }

  console.log('\nResumen de cuentas (guárdalas en un lugar seguro):')
  console.table(summary)
}

main().catch(err => {
  console.error('Fallo:', err.message)
  process.exit(1)
})
