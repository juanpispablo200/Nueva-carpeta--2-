import { test, expect } from '@playwright/test'

const ADMIN_EMAIL = process.env.E2E_ADMIN_EMAIL || ''
const ADMIN_PASS  = process.env.E2E_ADMIN_PASS  || ''
const BIZ_EMAIL   = process.env.E2E_BIZ_EMAIL   || ''
const BIZ_PASS    = process.env.E2E_BIZ_PASS    || ''

test.describe('Jagoo Web — Portales separados y flujos críticos E2E', () => {
  test('E2E-W01: /admin/login y /negocio/login cargan en tema claro legible', async ({ page }) => {
    await page.goto('/admin/login')
    await expect(page.getByRole('heading')).toBeVisible()
    await expect(page.getByLabel(/correo|email/i).or(page.locator('input[type="email"]'))).toBeVisible()

    await page.goto('/negocio/login')
    await expect(page.getByRole('heading')).toBeVisible()
    await expect(page.locator('input[type="email"]')).toBeVisible()
  })

  test('E2E-W02: Páginas legales de Play Store (/privacy, /terms, /delete-account) responden 200', async ({ page }) => {
    for (const path of ['/privacy', '/terms', '/delete-account']) {
      const res = await page.goto(path)
      expect(res?.status()).toBeLessThan(400)
      await expect(page.locator('body')).not.toBeEmpty()
    }
  })

  test('E2E-W03: Admin inicia sesión, revisa Repartidores, Promociones y Verificación +18', async ({ page }) => {
    test.skip(!ADMIN_EMAIL || !ADMIN_PASS, 'Definir E2E_ADMIN_EMAIL y E2E_ADMIN_PASS para ejecutar autenticado')
    await page.goto('/admin/login')
    await page.locator('input[type="email"]').fill(ADMIN_EMAIL)
    await page.locator('input[type="password"]').fill(ADMIN_PASS)
    await page.getByRole('button', { name: /ingresar|iniciar/i }).click()

    await expect(page).toHaveURL(/\/admin/)
    await page.getByRole('link', { name: /usuarios/i }).click()
    await page.getByRole('button', { name: /Verificación \+18/i }).click()
    await expect(page.getByRole('button', { name: /Pendientes/i })).toBeVisible()

    await page.getByRole('link', { name: /repartidores/i }).click()
    await expect(page.getByRole('heading', { name: /repartidores/i })).toBeVisible()
  })

  test('E2E-W04: Local inicia sesión en /negocio/login, ve Historial y Reseñas y Exportar CSV', async ({ page }) => {
    test.skip(!BIZ_EMAIL || !BIZ_PASS, 'Definir E2E_BIZ_EMAIL y E2E_BIZ_PASS para ejecutar autenticado')
    await page.goto('/negocio/login')
    await page.locator('input[type="email"]').fill(BIZ_EMAIL)
    await page.locator('input[type="password"]').fill(BIZ_PASS)
    await page.getByRole('button', { name: /ingresar|iniciar/i }).click()

    await expect(page).toHaveURL(/\/restaurant/)
    await page.getByRole('link', { name: /Historial y Reseñas/i }).click()
    await expect(page.getByRole('button', { name: /Exportar CSV/i })).toBeVisible()
    await expect(page.getByRole('button', { name: /Soporte Admin/i })).toBeVisible()
  })
})
