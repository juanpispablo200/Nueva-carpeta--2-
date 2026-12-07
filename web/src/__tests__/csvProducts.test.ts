import { describe, it, expect } from 'vitest'
import { parseProductsCsv, buildSampleCsv } from '../lib/csvProducts'

describe('Importación CSV de productos (validaciones de formulario/archivo)', () => {
  it('parsea CSV separado por comas con UTF-8 BOM y comillas', () => {
    const csv = `\uFEFFnombre,seccion,precio,descripcion,imagen_url,disponible
"Hamburguesa Doble","Clásicas",6.50,"Carne 200g, queso cheddar","",si
"Cola 500ml","Bebidas",$1.25,"Bien fría","",no`

    const res = parseProductsCsv(csv)
    expect(res.errors).toEqual([])
    expect(res.rows).toHaveLength(2)
    expect(res.rows[0]).toMatchObject({
      name: 'Hamburguesa Doble',
      section_name: 'Clásicas',
      price: 6.5,
      is_available: true,
    })
    expect(res.rows[1]).toMatchObject({
      name: 'Cola 500ml',
      price: 1.25,
      is_available: false,
    })
  })

  it('soporta punto y coma (Excel en español) y decimales con coma', () => {
    const csv = `Nombre;Precio;Sección
"Café Pasado";"2,75";"Cafetería"`
    const res = parseProductsCsv(csv)
    expect(res.errors).toEqual([])
    expect(res.rows[0].price).toBe(2.75)
    expect(res.rows[0].section_name).toBe('Cafetería')
  })

  it('reporta errores claros cuando faltan columnas o el precio es inválido', () => {
    expect(parseProductsCsv('solo_una_linea').errors.length).toBe(1)
    expect(parseProductsCsv('seccion,descripcion\nA,B').errors[0]).toContain('obligatorias')

    const bad = parseProductsCsv('nombre,precio\n,5.00\nTaco,-2\nPizza,abc')
    expect(bad.rows).toHaveLength(0)
    expect(bad.errors).toHaveLength(3)
  })

  it('genera plantillas válidas para cada vertical de negocio', () => {
    for (const type of ['restaurante', 'tienda', 'farmacia', 'licoreria'] as const) {
      const sample = buildSampleCsv(type)
      const parsed = parseProductsCsv(sample)
      expect(parsed.errors).toEqual([])
      expect(parsed.rows.length).toBeGreaterThan(0)
    }
  })
})
