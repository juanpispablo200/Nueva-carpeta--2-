-- ==========================================================================
-- JAGOO - PASO 6 (Opcional Demo): Catálogo realista de Tiendas, Farmacias OTC y Licorerías
-- Con fotos reales verificadas (Unsplash HTTP 200) y promociones activas.
-- Idempotente: puedes ejecutarlo en Supabase SQL Editor más de una vez.
-- ==========================================================================
BEGIN;

SET client_encoding = 'UTF8';

-- 1. Negocios nuevos (Tienda, Farmacia OTC, Licorería +18)
INSERT INTO public.restaurants (
  id, name, category, description, logo_url, cover_url, brand_color,
  rating, review_count, delivery_time, delivery_fee, min_order,
  is_open, is_featured, is_offer, offer_text,
  business_type, permit_number, is_active, phone
) VALUES
  (
    't1', 'Mini Market La Esquina', 'Abarrotes y Bebidas',
    'Bebidas frías, snacks, panadería diaria, lácteos y básicos de despensa en minutos.',
    'https://images.unsplash.com/photo-1604719312566-8912e9227c6a?w=300',
    'https://images.unsplash.com/photo-1542838132-92c53300491e?w=800',
    '#1B5E20', 4.8, 142, '15-25 min', 1.25, 5.00,
    true, true, true, '10% OFF en despensa',
    'tienda', 'COM-TIENDA-001', true, '593990001001'
  ),
  (
    't2', 'Despensa Express 24/7', 'Mercado y Conveniencia',
    'Frutas frescas, pan artesanal, gaseosas, agua y antojos para todo el día.',
    'https://images.unsplash.com/photo-1578916171728-46686eac8d58?w=300',
    'https://images.unsplash.com/photo-1534723452862-4c874018d66d?w=800',
    '#2E7D32', 4.6, 89, '20-30 min', 1.50, 6.00,
    true, false, false, NULL,
    'tienda', 'COM-TIENDA-002', true, '593990001002'
  ),
  (
    'f1', 'Farmacia Salud Total', 'Cuidado Personal y OTC',
    'Solo productos de venta libre (sin receta): vitaminas, primeros auxilios y cuidado diario.',
    'https://images.unsplash.com/photo-1587854692152-cbe660dbde88?w=300',
    'https://images.unsplash.com/photo-1631549916768-4119b2e5f926?w=800',
    '#0277BD', 4.9, 210, '15-25 min', 1.50, 5.00,
    true, true, true, 'Vitaminas -15%',
    'farmacia', 'ARCSA-OTC-101', true, '593990002001'
  ),
  (
    'f2', 'Botica Bienestar', 'Bienestar y Botiquín',
    'Analgésicos de venta libre, termómetros, cremas hidratantes y botiquín familiar.',
    'https://images.unsplash.com/photo-1576602976047-174e57a47881?w=300',
    'https://images.unsplash.com/photo-1584308666744-24d5c474f2ae?w=800',
    '#00838F', 4.7, 76, '20-30 min', 1.50, 5.00,
    true, false, false, NULL,
    'farmacia', 'ARCSA-OTC-102', true, '593990002002'
  ),
  (
    'l1', 'Licorería El Roble', 'Vinos y Cervezas (+18)',
    'Cervezas artesanales, vinos tintos, destilados selectos y hielo. Venta exclusiva +18 años.',
    'https://images.unsplash.com/photo-1514362545857-3bc16c4c7d1b?w=300',
    'https://images.unsplash.com/photo-1569529465841-dfecdab7503b?w=800',
    '#4A148C', 4.8, 165, '20-35 min', 2.00, 10.00,
    true, true, true, 'Pack Cervezas -15%',
    'licoreria', 'LIC-18-001', true, NULL
  ),
  (
    'l2', 'Bodega Nocturna', 'Destilados y Cócteles (+18)',
    'Whisky, ron añejo, vinos reserva y hielo listo para tu reunión. Exclusivo mayores de 18.',
    'https://images.unsplash.com/photo-1510812431401-41d2bd2722f3?w=300',
    'https://images.unsplash.com/photo-1527281400683-1aae777175f8?w=800',
    '#6A1B9A', 4.7, 94, '25-40 min', 2.00, 10.00,
    true, false, false, NULL,
    'licoreria', 'LIC-18-002', true, NULL
  )
ON CONFLICT (id) DO UPDATE SET
  name          = EXCLUDED.name,
  category      = EXCLUDED.category,
  description   = EXCLUDED.description,
  logo_url      = EXCLUDED.logo_url,
  cover_url     = EXCLUDED.cover_url,
  brand_color   = EXCLUDED.brand_color,
  delivery_time = EXCLUDED.delivery_time,
  delivery_fee  = EXCLUDED.delivery_fee,
  min_order     = EXCLUDED.min_order,
  is_open       = EXCLUDED.is_open,
  is_featured   = EXCLUDED.is_featured,
  is_offer      = EXCLUDED.is_offer,
  offer_text    = EXCLUDED.offer_text,
  business_type = EXCLUDED.business_type,
  permit_number = EXCLUDED.permit_number,
  is_active     = EXCLUDED.is_active,
  phone         = EXCLUDED.phone;

-- 2. Secciones de menú
INSERT INTO public.menu_sections (id, restaurant_id, name, sort_order, is_active) VALUES
  ('ms_t1_1', 't1', 'Bebidas y Snacks', 1, true),
  ('ms_t1_2', 't1', 'Despensa Diaria',  2, true),
  ('ms_t2_1', 't2', 'Frescos y Pan',    1, true),
  ('ms_t2_2', 't2', 'Bebidas Frías',    2, true),
  ('ms_f1_1', 'f1', 'Vitaminas y Alivio', 1, true),
  ('ms_f1_2', 'f1', 'Botiquín OTC',     2, true),
  ('ms_f2_1', 'f2', 'Cuidado y Salud',  1, true),
  ('ms_l1_1', 'l1', 'Cervezas y Vinos', 1, true),
  ('ms_l1_2', 'l1', 'Destilados y Hielo', 2, true),
  ('ms_l2_1', 'l2', 'Reserva y Mixers', 1, true)
ON CONFLICT (id) DO UPDATE SET
  name       = EXCLUDED.name,
  sort_order = EXCLUDED.sort_order,
  is_active  = EXCLUDED.is_active;

-- 3. Productos con imágenes reales verificadas
-- Nota: Farmacia siempre lleva requires_prescription = false (solo OTC).
--       Licorería activa automáticamente is_age_restricted = true mediante trigger.
INSERT INTO public.dishes (
  id, restaurant_id, restaurant_name, section_name, name, description,
  price, image_url, is_available, is_popular, is_offer, offer_badge,
  is_age_restricted, requires_prescription
) VALUES
  -- Tienda t1
  ('d26', 't1', 'Mini Market La Esquina', 'Bebidas y Snacks', 'Agua Mineral Sin Gas 1L', 'Botella de agua purificada bien fría lista para tomar.', 1.25, 'https://images.unsplash.com/photo-1548839140-29a749e1cf4d?w=500', true, true, false, NULL, false, false),
  ('d27', 't1', 'Mini Market La Esquina', 'Bebidas y Snacks', 'Gaseosa Cola Familiar 1.5L', 'Refresco sabor cola ideal para acompañar tus comidas.', 2.50, 'https://images.unsplash.com/photo-1622483767028-3f66f32aef97?w=500', true, true, false, NULL, false, false),
  ('d28', 't1', 'Mini Market La Esquina', 'Bebidas y Snacks', 'Papas Fritas Crujientes 150g', 'Snacks salados de papa natural en bolsa familiar.', 2.25, 'https://images.unsplash.com/photo-1566478989037-eec170784d0b?w=500', true, false, true, '-15%', false, false),
  ('d29', 't1', 'Mini Market La Esquina', 'Despensa Diaria', 'Leche Entera Fresca 1L', 'Leche pasteurizada de vaca en envase tetra pak.', 1.60, 'https://images.unsplash.com/photo-1550583724-b2692b85b150?w=500', true, false, false, NULL, false, false),

  -- Tienda t2
  ('d30', 't2', 'Despensa Express 24/7', 'Frescos y Pan', 'Pan Artesanal Recién Horneado', 'Hogaza crujiente de masa madre horneada cada mañana.', 3.20, 'https://images.unsplash.com/photo-1509440159596-0249088772ff?w=500', true, true, false, NULL, false, false),
  ('d31', 't2', 'Despensa Express 24/7', 'Frescos y Pan', 'Canasta Mixta de Frutas', 'Selección fresca de frutas de temporada (1.5 kg).', 5.50, 'https://images.unsplash.com/photo-1610832958506-aa56368176cf?w=500', true, true, true, 'Fresco', false, false),
  ('d32', 't2', 'Despensa Express 24/7', 'Bebidas Frías', 'Pack 2 Aguas Naturales 600ml', 'Dúo hidratante para llevar contigo.', 1.80, 'https://images.unsplash.com/photo-1548839140-29a749e1cf4d?w=500', true, false, false, NULL, false, false),

  -- Farmacia f1 (estrictamente OTC venta libre)
  ('d33', 'f1', 'Farmacia Salud Total', 'Vitaminas y Alivio', 'Vitamina C + Zinc 30 Cápsulas', 'Suplemento antioxidante de venta libre para reforzar defensas.', 8.50, 'https://images.unsplash.com/photo-1584308666744-24d5c474f2ae?w=500', true, true, true, '-15%', false, false),
  ('d34', 'f1', 'Farmacia Salud Total', 'Vitaminas y Alivio', 'Analgésico OTC Paracetamol 500mg', 'Caja x 20 tabletas para alivio de dolor leve y fiebre (venta libre).', 3.75, 'https://images.unsplash.com/photo-1550572017-edd951b55104?w=500', true, true, false, NULL, false, false),
  ('d35', 'f1', 'Farmacia Salud Total', 'Botiquín OTC', 'Kit Botiquín Primeros Auxilios', 'Incluye gasas estériles, curitas, alcohol antiséptico y esparadrapo.', 12.90, 'https://images.unsplash.com/photo-1603398938378-e54eab446dde?w=500', true, false, false, NULL, false, false),

  -- Farmacia f2 (estrictamente OTC venta libre)
  ('d36', 'f2', 'Botica Bienestar', 'Cuidado y Salud', 'Crema Hidratante Dermatológica', 'Loción reparadora sin fragancia para piel sensible (venta libre).', 9.90, 'https://images.unsplash.com/photo-1556228720-195a672e8a03?w=500', true, true, false, NULL, false, false),
  ('d37', 'f2', 'Botica Bienestar', 'Cuidado y Salud', 'Termómetro Digital Rápido', 'Lectura precisa en segundos con pantalla LCD.', 7.50, 'https://images.unsplash.com/photo-1584017911766-d451b3d0e843?w=500', true, false, false, NULL, false, false),
  ('d38', 'f2', 'Botica Bienestar', 'Cuidado y Salud', 'Multivitamínico Diario x 30', 'Complejo vitamínico B, C y minerales esenciales sin receta.', 11.20, 'https://images.unsplash.com/photo-1584308666744-24d5c474f2ae?w=500', true, false, false, NULL, false, false),

  -- Licorería l1 (+18 automático por trigger)
  ('d39', 'l1', 'Licorería El Roble', 'Cervezas y Vinos', 'Six Pack Cerveza Artesanal IPA', '6 botellas de 330ml bien frías. Solo mayores de 18 años.', 12.00, 'https://images.unsplash.com/photo-1535958636474-b021ee887b13?w=500', true, true, true, '-15%', true, false),
  ('d40', 'l1', 'Licorería El Roble', 'Cervezas y Vinos', 'Vino Tinto Cabernet Reserva 750ml', 'Vino tinto seco de cuerpo medio. Exclusivo mayores de 18 años.', 14.50, 'https://images.unsplash.com/photo-1510812431401-41d2bd2722f3?w=500', true, true, false, NULL, true, false),
  ('d41', 'l1', 'Licorería El Roble', 'Destilados y Hielo', 'Ron Añejo Especial 750ml', 'Ron añejado en barricas de roble. Venta exclusiva +18 años.', 18.00, 'https://images.unsplash.com/photo-1514362545857-3bc16c4c7d1b?w=500', true, false, false, NULL, true, false),
  ('d42', 'l1', 'Licorería El Roble', 'Destilados y Hielo', 'Bolsa de Hielo 3kg + Limones', 'Hielo purificado en cubos con 4 limones frescos.', 3.50, 'https://images.unsplash.com/photo-1551024709-8f23befc6f87?w=500', true, false, false, NULL, true, false),

  -- Licorería l2 (+18 automático por trigger)
  ('d43', 'l2', 'Bodega Nocturna', 'Reserva y Mixers', 'Whisky Escocés 12 Años 750ml', 'Blend escocés suave de 12 años. Exclusivo mayores de 18 años.', 34.00, 'https://images.unsplash.com/photo-1527281400683-1aae777175f8?w=500', true, true, false, NULL, true, false),
  ('d44', 'l2', 'Bodega Nocturna', 'Reserva y Mixers', 'Vino Malbec Selección 750ml', 'Aroma a frutos rojos y notas de roble. Solo +18 años.', 16.00, 'https://images.unsplash.com/photo-1510812431401-41d2bd2722f3?w=500', true, false, true, 'Promo', true, false),
  ('d45', 'l2', 'Bodega Nocturna', 'Reserva y Mixers', 'Pack 12 Cervezas Lager Frías', 'Caja x 12 botellas de cerveza rubia clásica. Solo +18 años.', 19.50, 'https://images.unsplash.com/photo-1535958636474-b021ee887b13?w=500', true, true, false, NULL, true, false)
ON CONFLICT (id) DO UPDATE SET
  section_name          = EXCLUDED.section_name,
  name                  = EXCLUDED.name,
  description           = EXCLUDED.description,
  price                 = EXCLUDED.price,
  image_url             = EXCLUDED.image_url,
  is_available          = EXCLUDED.is_available,
  is_popular            = EXCLUDED.is_popular,
  is_offer              = EXCLUDED.is_offer,
  offer_badge           = EXCLUDED.offer_badge,
  requires_prescription = false;

-- 4. Promociones activas para el banner de la app (si ya existe tabla promotions)
INSERT INTO public.promotions (id, restaurant_id, title, discount_percent, starts_at, ends_at, is_active) VALUES
  ('a1000000-0000-0000-0000-000000000001', 't1', 'Despensa rápida con 10% OFF', 10, now(), now() + interval '90 days', true),
  ('a1000000-0000-0000-0000-000000000002', 'f1', 'Semana de vitaminas OTC -15%', 15, now(), now() + interval '90 days', true),
  ('a1000000-0000-0000-0000-000000000003', 'l1', 'Noche de cervezas (+18) -15%', 15, now(), now() + interval '90 days', true)
ON CONFLICT (id) DO UPDATE SET
  title            = EXCLUDED.title,
  discount_percent = EXCLUDED.discount_percent,
  ends_at          = EXCLUDED.ends_at,
  is_active        = EXCLUDED.is_active;

COMMIT;
