import type { BusinessType } from './types'

export interface ParsedCsvProduct {
  name: string
  section_name: string
  price: number
  description: string
  image_url: string
  is_available: boolean
}

export interface CsvParseResult {
  rows: ParsedCsvProduct[]
  errors: string[]
}

function splitCsvLine(line: string, delimiter: string): string[] {
  const result: string[] = []
  let current = ''
  let inQuotes = false

  for (let i = 0; i < line.length; i++) {
    const ch = line[i]
    if (ch === '"') {
      if (inQuotes && line[i + 1] === '"') {
        current += '"'
        i++
      } else {
        inQuotes = !inQuotes
      }
    } else if (ch === delimiter && !inQuotes) {
      result.push(current.trim())
      current = ''
    } else {
      current += ch
    }
  }
  result.push(current.trim())
  return result
}

function normalizeHeader(h: string): string {
  return h
    .replace(/^\uFEFF/, '')
    .trim()
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
}

export function parseProductsCsv(text: string): CsvParseResult {
  const cleaned = text.replace(/^\uFEFF/, '').replace(/\r\n/g, '\n').replace(/\r/g, '\n')
  const lines = cleaned.split('\n').map(l => l.trim()).filter(Boolean)
  if (lines.length < 2) {
    return { rows: [], errors: ['El archivo CSV debe tener encabezados y al menos una fila de producto.'] }
  }

  // Excel en español suele usar ';' en lugar de ','
  const firstLine = lines[0]
  const delimiter = (firstLine.split(';').length > firstLine.split(',').length) ? ';' : ','
  const headers = splitCsvLine(firstLine, delimiter).map(normalizeHeader)

  const idxName  = headers.findIndex(h => ['nombre', 'name', 'producto', 'plato'].includes(h))
  const idxSec   = headers.findIndex(h => ['seccion', 'section', 'section_name', 'categoria', 'category'].includes(h))
  const idxPrice = headers.findIndex(h => ['precio', 'price', 'valor'].includes(h))
  const idxDesc  = headers.findIndex(h => ['descripcion', 'description', 'detalle'].includes(h))
  const idxImg   = headers.findIndex(h => ['imagen_url', 'image_url', 'imagen', 'foto', 'url'].includes(h))
  const idxAvail = headers.findIndex(h => ['disponible', 'is_available', 'available', 'activo'].includes(h))

  if (idxName === -1 || idxPrice === -1) {
    return {
      rows: [],
      errors: ['Faltan columnas obligatorias: incluye al menos "nombre" y "precio" en la primera fila.'],
    }
  }

  const rows: ParsedCsvProduct[] = []
  const errors: string[] = []

  for (let i = 1; i < lines.length; i++) {
    const cols = splitCsvLine(lines[i], delimiter)
    const name = (cols[idxName] ?? '').trim()
    const rawPrice = (cols[idxPrice] ?? '').replace('$', '').replace(',', '.').trim()
    const price = parseFloat(rawPrice)

    if (!name) {
      errors.push(`Fila ${i + 1}: falta el nombre del producto.`)
      continue
    }
    if (!Number.isFinite(price) || price <= 0) {
      errors.push(`Fila ${i + 1} (${name}): precio inválido "${cols[idxPrice] ?? ''}".`)
      continue
    }

    const section_name = idxSec >= 0 ? (cols[idxSec] ?? '').trim() || 'General' : 'General'
    const description  = idxDesc >= 0 ? (cols[idxDesc] ?? '').trim() : ''
    const image_url    = idxImg >= 0 ? (cols[idxImg] ?? '').trim() : ''
    const rawAvail     = idxAvail >= 0 ? (cols[idxAvail] ?? '').trim().toLowerCase() : 'si'
    const is_available = !['no', 'false', '0', 'inactivo'].includes(rawAvail)

    rows.push({
      name,
      section_name,
      price: Math.round(price * 100) / 100,
      description,
      image_url,
      is_available,
    })
  }

  return { rows, errors }
}

export function buildSampleCsv(type: BusinessType | null): string {
  const header = 'nombre,seccion,precio,descripcion,imagen_url,disponible'
  const samples =
    type === 'tienda'
      ? [
          '"Papel Higiénico Familia x4","Aseo Hogar",3.25,"Paquete de 4 rollos doble hoja","",si',
          '"Agua Sin Gas 1.5L","Bebidas",0.90,"Botella 1.5 litros","",si',
        ]
      : type === 'licoreria'
        ? [
            '"Cerveza Pilsener Six Pack","Cervezas",7.50,"6 latas de 330ml (+18)","",si',
            '"Vino Tinto Reservado 750ml","Vinos",14.00,"Botella 750ml (+18)","",si',
          ]
        : type === 'farmacia'
          ? [
              '"Paracetamol 500mg Caja x10","Venta Libre",2.50,"Analgésico de venta libre","",si',
              '"Alcohol Antiséptico 250ml","Primeros Auxilios",1.80,"Uso externo","",si',
            ]
          : [
              '"Hamburguesa Clásica","Hamburguesas",5.50,"Carne a la parrilla, queso cheddar y papas","",si',
              '"Limonada Natural","Bebidas",2.00,"Vaso 400ml bien fría","",si',
            ]
  return '\uFEFF' + [header, ...samples].join('\n')
}
