/**
 * Ejecuta en orden los scripts de despliegue de Jagoo contra tu proyecto Supabase
 * usando la API oficial de administración (Management API):
 *   00_extensiones.sql -> 01_parte_A.sql -> 02_parte_B.sql -> 03_parte_C.sql
 *   -> 04_hardening.sql -> 05_promociones.sql
 *   -> migrations/20240401000026_admin_delete_rpcs.sql
 *   -> (opcional) 06_catalogo_demo.sql
 *   + NOTIFY pgrst, 'reload schema';
 *
 * Requisitos (NO guardes el token en archivos ni en git):
 *   $env:SUPABASE_ACCESS_TOKEN="sbp_..."   # desde supabase.com/dashboard/account/tokens
 *   node supabase/scripts/deploy-db.mjs
 *
 * Para omitir el catálogo demo, pasa --sin-demo.
 */

import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const TOKEN = process.env.SUPABASE_ACCESS_TOKEN || ''
const REF   = process.env.SUPABASE_PROJECT_REF || 'tjgavwygdotetoatitju'
const WITH_DEMO = !process.argv.includes('--sin-demo')

if (!TOKEN) {
  console.error('ERROR: Define SUPABASE_ACCESS_TOKEN en tu entorno antes de ejecutar.')
  console.error('Genera tu token en: https://supabase.com/dashboard/account/tokens')
  process.exit(1)
}

const here = path.dirname(fileURLToPath(import.meta.url))
const deployDir = path.resolve(here, '..', 'deploy')
const migrationsDir = path.resolve(here, '..', 'migrations')

const STEPS = [
  { dir: deployDir, file: '00_extensiones.sql' },
  { dir: deployDir, file: '01_parte_A.sql' },
  { dir: deployDir, file: '02_parte_B.sql' },
  { dir: deployDir, file: '03_parte_C.sql' },
  { dir: deployDir, file: '04_hardening.sql' },
  { dir: deployDir, file: '05_promociones.sql' },
  { dir: migrationsDir, file: '20240401000026_admin_delete_rpcs.sql' },
  ...(WITH_DEMO ? [{ dir: deployDir, file: '06_catalogo_demo.sql' }] : []),
]

async function runSql(label, sql) {
  const res = await fetch(`https://api.supabase.com/v1/projects/${REF}/database/query`, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${TOKEN}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ query: sql }),
  })
  const text = await res.text()
  if (!res.ok) {
    throw new Error(`Fallo en ${label} (HTTP ${res.status}): ${text}`)
  }
  console.log(`OK   ${label}`)
}

async function main() {
  for (const step of STEPS) {
    const sql = fs.readFileSync(path.join(step.dir, step.file), 'utf8')
    await runSql(step.file, sql)
  }
  await runSql("NOTIFY pgrst, 'reload schema'", "NOTIFY pgrst, 'reload schema';")
  console.log('\nListo: base de datos actualizada y cache de PostgREST recargada.')
}

main().catch(err => {
  console.error(err.message)
  process.exit(1)
})
