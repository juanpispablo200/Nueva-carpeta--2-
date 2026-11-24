import { supabase } from './supabase'

/**
 * Los comprobantes y las recetas viven en buckets PRIVADOS. Para verlos se pide
 * una URL firmada que vence a los 5 minutos. Los comprobantes antiguos se
 * guardaron como URL completa: esas se devuelven tal cual.
 */
export async function signedUrl(bucket: 'payment-proofs' | 'prescriptions', path: string): Promise<string | null> {
  if (path.startsWith('http')) return path
  const { data, error } = await supabase.storage.from(bucket).createSignedUrl(path, 300)
  return error ? null : data.signedUrl
}

/**
 * Reduce resolución y peso de una imagen en el navegador antes de subirla
 * al bucket público `menu-images` (límite 3 MB). Si no se puede decodificar,
 * devuelve el archivo original.
 */
export async function compressImage(file: File, maxWidth = 1000, quality = 0.85): Promise<Blob | File> {
  if (!file.type.startsWith('image/') || file.type === 'image/gif') return file
  try {
    const bmp = await createImageBitmap(file)
    const scale = bmp.width > maxWidth ? maxWidth / bmp.width : 1
    const w = Math.max(1, Math.round(bmp.width * scale))
    const h = Math.max(1, Math.round(bmp.height * scale))
    const canvas = document.createElement('canvas')
    canvas.width = w
    canvas.height = h
    const ctx = canvas.getContext('2d')
    if (!ctx) { bmp.close(); return file }
    ctx.drawImage(bmp, 0, 0, w, h)
    bmp.close()
    const blob = await new Promise<Blob | null>(res => canvas.toBlob(res, 'image/jpeg', quality))
    return blob && blob.size < file.size ? blob : file
  } catch {
    return file
  }
}

/** Sube una imagen comprimida al bucket público `menu-images` y devuelve su URL pública. */
export async function uploadPublicImage(folder: string, file: File, maxWidth = 1000): Promise<string> {
  const optimized = await compressImage(file, maxWidth)
  const isJpeg = optimized !== file
  const ext = isJpeg ? 'jpg' : (file.name.split('.').pop()?.toLowerCase() || 'jpg')
  const contentType = isJpeg ? 'image/jpeg' : (file.type || 'image/jpeg')
  const safeFolder = folder.replace(/[^a-zA-Z0-9/_-]/g, '_')
  const path = `${safeFolder}/${Date.now()}_${Math.random().toString(36).slice(2, 6)}.${ext}`

  const { error } = await supabase.storage.from('menu-images').upload(path, optimized, {
    contentType,
    upsert: true,
  })
  if (error) throw error
  const { data } = supabase.storage.from('menu-images').getPublicUrl(path)
  return data.publicUrl
}
