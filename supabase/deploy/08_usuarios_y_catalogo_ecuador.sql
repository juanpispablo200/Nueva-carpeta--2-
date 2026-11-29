-- ============================================================================
-- JAGOO - PASO 8: Usuarios de Prueba (todos los roles y negocios)
--                 + Catálogo Real de Productos de Ecuador
--                   (Tiendas/Supermercado, Farmacias OTC y Licorerías +18)
-- Idempotente: puedes ejecutarlo más de una vez sin duplicar datos.
-- ============================================================================
BEGIN;

SET client_encoding = 'UTF8';

-- ── 1. USUARIOS DE PRUEBA (contraseña para todos: Jagoo2026!) ───────────────
-- Incluye:
--   * restaurante@jagoo.com    -> Dueño Restaurante (r1)
--   * tienda@jagoo.com         -> Dueño Tienda / Minimarket (t1)
--   * farmacia@jagoo.com       -> Dueño Farmacia OTC (f1)
--   * licoreria@jagoo.com      -> Dueño Licorería +18 (l1)
--   * repartidor@jagoo.com     -> Repartidor Jagoo Rider (moto)
--   * cliente.adulto@jagoo.com -> Cliente +18 (nacido 1995-05-15, SÍ puede comprar alcohol)
--   * cliente.menor@jagoo.com  -> Cliente <18 (nacido 2012-03-10, BLOQUEADO en Licorería)
DO $$
DECLARE
  v_users jsonb := '[
    {"email":"restaurante@jagoo.com","name":"Dueño Restaurante Jagoo","phone":"0990001000","role":"restaurant","birth_date":"1990-01-10","rest_id":"r1","vehicle":null,"plate":null},
    {"email":"tienda@jagoo.com","name":"Mini Market La Esquina","phone":"0990001001","role":"restaurant","birth_date":"1988-06-20","rest_id":"t1","vehicle":null,"plate":null},
    {"email":"farmacia@jagoo.com","name":"Farmacia Salud Total","phone":"0990002001","role":"restaurant","birth_date":"1985-09-12","rest_id":"f1","vehicle":null,"plate":null},
    {"email":"licoreria@jagoo.com","name":"Licorería El Roble","phone":"0990003001","role":"restaurant","birth_date":"1987-11-05","rest_id":"l1","vehicle":null,"plate":null},
    {"email":"repartidor@jagoo.com","name":"Carlos Moto Rider","phone":"0990004001","role":"repartidor","birth_date":"1996-04-18","rest_id":null,"vehicle":"moto","plate":"JA-482E"},
    {"email":"cliente.adulto@jagoo.com","name":"Andrés Adulto (+18)","phone":"0990005001","role":"customer","birth_date":"1995-05-15","rest_id":null,"vehicle":null,"plate":null},
    {"email":"cliente.menor@jagoo.com","name":"Mateo Menor (<18)","phone":"0990005002","role":"customer","birth_date":"2012-03-10","rest_id":null,"vehicle":null,"plate":null}
  ]'::jsonb;
  v_item jsonb;
  v_uid uuid;
  v_email text;
  v_hash text;
BEGIN
  v_hash := extensions.crypt('Jagoo2026!', extensions.gen_salt('bf'));

  FOR v_item IN SELECT * FROM jsonb_array_elements(v_users) LOOP
    v_email := lower(v_item->>'email');

    SELECT id INTO v_uid FROM auth.users WHERE lower(email) = v_email LIMIT 1;

    IF v_uid IS NULL THEN
      v_uid := gen_random_uuid();
      INSERT INTO auth.users (
        instance_id, id, aud, role, email, encrypted_password,
        email_confirmed_at, created_at, updated_at,
        raw_app_meta_data, raw_user_meta_data,
        confirmation_token, email_change, email_change_token_new, recovery_token
      ) VALUES (
        '00000000-0000-0000-0000-000000000000',
        v_uid,
        'authenticated',
        'authenticated',
        v_email,
        v_hash,
        now(), now(), now(),
        '{"provider":"email","providers":["email"]}'::jsonb,
        jsonb_build_object('full_name', v_item->>'name', 'phone', v_item->>'phone'),
        '', '', '', ''
      );

      INSERT INTO auth.identities (
        id, user_id, identity_data, provider, provider_id,
        last_sign_in_at, created_at, updated_at
      ) VALUES (
        gen_random_uuid(),
        v_uid,
        jsonb_build_object('sub', v_uid::text, 'email', v_email, 'email_verified', true, 'phone_verified', false),
        'email',
        v_uid::text,
        now(), now(), now()
      ) ON CONFLICT DO NOTHING;
    ELSE
      UPDATE auth.users
      SET encrypted_password = v_hash,
          email_confirmed_at = COALESCE(email_confirmed_at, now()),
          updated_at = now()
      WHERE id = v_uid;
    END IF;

    INSERT INTO public.profiles (id, full_name, phone, role, is_active, is_available, birth_date, vehicle_type, plate)
    VALUES (
      v_uid,
      v_item->>'name',
      v_item->>'phone',
      v_item->>'role',
      true,
      (v_item->>'role' = 'repartidor'),
      (v_item->>'birth_date')::date,
      NULLIF(v_item->>'vehicle', ''),
      NULLIF(v_item->>'plate', '')
    )
    ON CONFLICT (id) DO UPDATE SET
      full_name    = EXCLUDED.full_name,
      phone        = EXCLUDED.phone,
      role         = EXCLUDED.role,
      is_active    = true,
      is_available = EXCLUDED.is_available,
      birth_date   = EXCLUDED.birth_date,
      vehicle_type = EXCLUDED.vehicle_type,
      plate        = EXCLUDED.plate;

    IF v_item->>'rest_id' IS NOT NULL THEN
      UPDATE public.restaurants
      SET owner_id = v_uid
      WHERE id = v_item->>'rest_id';
    END IF;
  END LOOP;
END $$;

-- ── 2. SECCIONES REALES DE SUPERMERCADO, FARMACIA OTC Y LICORERÍA (+18) ─────
INSERT INTO public.menu_sections (id, restaurant_id, name, sort_order, is_active) VALUES
  ('ms_t1_3', 't1', 'Limpieza y Hogar',     3, true),
  ('ms_t1_4', 't1', 'Cuidado Personal',     4, true),
  ('ms_t1_5', 't1', 'Abarrotes Ecuador',    5, true),
  ('ms_t2_3', 't2', 'Despensa y Limpieza',  3, true),
  ('ms_f1_3', 'f1', 'Gripe y Dolor OTC',    3, true),
  ('ms_f1_4', 'f1', 'Bebés y Cuidado',      4, true),
  ('ms_f2_2', 'f2', 'Alivio y Botiquín',    2, true),
  ('ms_l1_3', 'l1', 'Licores Nacionales',   3, true),
  ('ms_l2_2', 'l2', 'Cervezas y Cócteles',  2, true)
ON CONFLICT (id) DO UPDATE SET
  name = EXCLUDED.name, sort_order = EXCLUDED.sort_order, is_active = true;

-- ── 3. CATÁLOGO REAL ECUATORIANO (TIENDAS, FARMACIAS OTC, LICORERÍAS +18) ───
INSERT INTO public.dishes (
  id, restaurant_id, restaurant_name, section_name, name, description,
  price, image_url, is_available, is_popular, is_offer, offer_badge,
  is_age_restricted, requires_prescription
) VALUES
  -- ── TIENDA / SUPERMERCADO t1 (Mini Market La Esquina) ────────────────────
  ('d50', 't1', 'Mini Market La Esquina', 'Limpieza y Hogar', 'Papel Higiénico Familia Megarrollo x4', 'Paquete de 4 rollos triple hoja suave y resistente.', 2.85, 'https://images.unsplash.com/photo-1584556812952-905ffd0c611a?w=500', true, true, false, NULL, false, false),
  ('d51', 't1', 'Mini Market La Esquina', 'Limpieza y Hogar', 'Papel Higiénico Scott Rindemax x12', 'Pack ahorro familiar de 12 rollos doble hoja.', 6.90, 'https://images.unsplash.com/photo-1584556812952-905ffd0c611a?w=500', true, true, true, 'Ahorro', false, false),
  ('d52', 't1', 'Mini Market La Esquina', 'Limpieza y Hogar', 'Detergente en Polvo Deja Limón 1kg', 'Detergente clásico ecuatoriano para ropa blanca y de color.', 3.25, 'https://images.unsplash.com/photo-1583947215259-38e31be8751f?w=500', true, true, false, NULL, false, false),
  ('d53', 't1', 'Mini Market La Esquina', 'Limpieza y Hogar', 'Cloro Clorox Tradicional 1L', 'Desinfectante y blanqueador concentrado para el hogar.', 1.75, 'https://images.unsplash.com/photo-1583947215259-38e31be8751f?w=500', true, false, false, NULL, false, false),
  ('d54', 't1', 'Mini Market La Esquina', 'Limpieza y Hogar', 'Lavavajillas Lava Limón 500g', 'Crema lavavajillas desengrasante aroma limón.', 1.95, 'https://images.unsplash.com/photo-1583947215259-38e31be8751f?w=500', true, false, false, NULL, false, false),
  ('d55', 't1', 'Mini Market La Esquina', 'Limpieza y Hogar', 'Servilletas Familia Acolchadas x100', 'Paquete de 100 servilletas blancas para mesa.', 1.35, 'https://images.unsplash.com/photo-1584556812952-905ffd0c611a?w=500', true, false, false, NULL, false, false),

  ('d56', 't1', 'Mini Market La Esquina', 'Cuidado Personal', 'Pasta Dental Colgate Triple Acción 75ml', 'Protección anticaries, blancura y aliento fresco.', 2.10, 'https://images.unsplash.com/photo-1559591937-e68214373e23?w=500', true, true, false, NULL, false, false),
  ('d57', 't1', 'Mini Market La Esquina', 'Cuidado Personal', 'Jabón de Baño Protex Avena 110g', 'Jabón antibacterial con extracto de avena.', 1.15, 'https://images.unsplash.com/photo-1600857062241-98e5dba7f214?w=500', true, false, false, NULL, false, false),
  ('d58', 't1', 'Mini Market La Esquina', 'Cuidado Personal', 'Shampoo Head & Shoulders Limpieza 375ml', 'Control caspa y frescura diaria.', 6.20, 'https://images.unsplash.com/photo-1556228720-195a672e8a03?w=500', true, false, false, NULL, false, false),
  ('d59', 't1', 'Mini Market La Esquina', 'Cuidado Personal', 'Desodorante Rexona Clinical Roll-On', 'Protección seca 48 horas.', 3.80, 'https://images.unsplash.com/photo-1556228720-195a672e8a03?w=500', true, false, false, NULL, false, false),

  ('d60', 't1', 'Mini Market La Esquina', 'Abarrotes Ecuador', 'Arroz Flor Grano Largo 2kg', 'Arroz envejecido ecuatoriano de grano entero.', 2.65, 'https://images.unsplash.com/photo-1586201375761-83865001e31c?w=500', true, true, false, NULL, false, false),
  ('d61', 't1', 'Mini Market La Esquina', 'Abarrotes Ecuador', 'Aceite La Favorita 1L', 'Aceite vegetal 100% puro para cocinar.', 2.95, 'https://images.unsplash.com/photo-1474979266404-7eaacbcd87c5?w=500', true, true, false, NULL, false, false),
  ('d62', 't1', 'Mini Market La Esquina', 'Abarrotes Ecuador', 'Atún Real en Aceite 180g', 'Lomitos de atún ecuatoriano abrefácil.', 1.85, 'https://images.unsplash.com/photo-1534483509719-3feaee7c30da?w=500', true, true, false, NULL, false, false),
  ('d63', 't1', 'Mini Market La Esquina', 'Abarrotes Ecuador', 'Azúcar Valdez Blanca 1kg', 'Azúcar refinada ecuatoriana.', 1.25, 'https://images.unsplash.com/photo-1586201375761-83865001e31c?w=500', true, false, false, NULL, false, false),
  ('d64', 't1', 'Mini Market La Esquina', 'Abarrotes Ecuador', 'Fideo Tallarín Don Vittorio 400g', 'Pasta de sémola de trigo tradicional.', 1.40, 'https://images.unsplash.com/photo-1551462147-37885acc36f1?w=500', true, false, false, NULL, false, false),
  ('d65', 't1', 'Mini Market La Esquina', 'Abarrotes Ecuador', 'Cubeta de Huevos Indaves x15', '15 huevos frescos medianos seleccionados.', 3.20, 'https://images.unsplash.com/photo-1582722872445-44dc5f7e3c8f?w=500', true, true, false, NULL, false, false),
  ('d66', 't1', 'Mini Market La Esquina', 'Abarrotes Ecuador', 'Café Soluble Pres2 50g', 'Café 100% ecuatoriano instantáneo.', 2.45, 'https://images.unsplash.com/photo-1559056199-641a0ac8b55e?w=500', true, false, false, NULL, false, false),

  ('d67', 't1', 'Mini Market La Esquina', 'Despensa Diaria', 'Leche Entera Vita 1L', 'Leche entera ecuatoriana pasteurizada UHT.', 1.15, 'https://images.unsplash.com/photo-1550583724-b2692b85b150?w=500', true, true, false, NULL, false, false),
  ('d68', 't1', 'Mini Market La Esquina', 'Despensa Diaria', 'Yogurt Toni Frutilla 1L', 'Yogurt con probióticos sabor frutilla.', 2.75, 'https://images.unsplash.com/photo-1550583724-b2692b85b150?w=500', true, false, false, NULL, false, false),
  ('d69', 't1', 'Mini Market La Esquina', 'Despensa Diaria', 'Pan de Molde Supán Blanco 450g', 'Pan tajado suave ideal para sánduches.', 2.15, 'https://images.unsplash.com/photo-1509440159596-0249088772ff?w=500', true, true, false, NULL, false, false),
  ('d70', 't1', 'Mini Market La Esquina', 'Bebidas y Snacks', 'Agua Mineral Güitig 1.5L', 'Agua mineral naturalmente gasificada del Ecuador.', 1.45, 'https://images.unsplash.com/photo-1548839140-29a749e1cf4d?w=500', true, true, false, NULL, false, false),
  ('d71', 't1', 'Mini Market La Esquina', 'Bebidas y Snacks', 'Pony Malta 1L', 'Bebida de malta refrescante y nutritiva.', 1.50, 'https://images.unsplash.com/photo-1622483767028-3f66f32aef97?w=500', true, false, false, NULL, false, false),
  ('d72', 't1', 'Mini Market La Esquina', 'Bebidas y Snacks', 'Galletas Amor Vainilla 175g', 'Wafers clásicos ecuatorianos rellenos de vainilla.', 1.65, 'https://images.unsplash.com/photo-1558961363-fa8fdf82db35?w=500', true, true, false, NULL, false, false),

  -- ── TIENDA t2 (Despensa Express 24/7) ────────────────────────────────────
  ('d73', 't2', 'Despensa Express 24/7', 'Despensa y Limpieza', 'Papel Higiénico Familia x6 Rollos', '6 rollos doble hoja de alta absorción.', 3.90, 'https://images.unsplash.com/photo-1584556812952-905ffd0c611a?w=500', true, true, false, NULL, false, false),
  ('d74', 't2', 'Despensa Express 24/7', 'Despensa y Limpieza', 'Sal Yodada Cris-Sal 1kg', 'Sal refinada ecuatoriana para cocina.', 0.85, 'https://images.unsplash.com/photo-1586201375761-83865001e31c?w=500', true, false, false, NULL, false, false),
  ('d75', 't2', 'Despensa Express 24/7', 'Despensa y Limpieza', 'Queso Fresco Reyqueso 500g', 'Queso fresco pasteurizado ecuatoriano.', 3.60, 'https://images.unsplash.com/photo-1550583724-b2692b85b150?w=500', true, true, false, NULL, false, false),
  ('d76', 't2', 'Despensa Express 24/7', 'Bebidas Frías', 'Coca-Cola Original 2L', 'Gaseosa Coca-Cola bien fría botella retornable/PET.', 2.75, 'https://images.unsplash.com/photo-1622483767028-3f66f32aef97?w=500', true, true, false, NULL, false, false),

  -- ── FARMACIA f1 (Farmacia Salud Total — 100% OTC venta libre Ecuador) ───
  ('d77', 'f1', 'Farmacia Salud Total', 'Gripe y Dolor OTC', 'Umbral Paracetamol 500mg x20', 'Analgésico y antipirético de venta libre para dolor y fiebre.', 3.20, 'https://images.unsplash.com/photo-1550572017-edd951b55104?w=500', true, true, false, NULL, false, false),
  ('d78', 'f1', 'Farmacia Salud Total', 'Gripe y Dolor OTC', 'Buprex Ibuprofeno 400mg x10', 'Antiinflamatorio OTC para dolores musculares y de cabeza.', 4.50, 'https://images.unsplash.com/photo-1584308666744-24d5c474f2ae?w=500', true, true, false, NULL, false, false),
  ('d79', 'f1', 'Farmacia Salud Total', 'Gripe y Dolor OTC', 'Lemon Flu Sobres Antigripal x6', 'Alivio rápido de congestión nasal, fiebre y malestar general.', 4.90, 'https://images.unsplash.com/photo-1584308666744-24d5c474f2ae?w=500', true, true, true, 'Top', false, false),
  ('d80', 'f1', 'Farmacia Salud Total', 'Gripe y Dolor OTC', 'Pedialyte Suero Oral Manzana 500ml', 'Solución de rehidratación oral con electrolitos y zinc.', 4.25, 'https://images.unsplash.com/photo-1550572017-edd951b55104?w=500', true, true, false, NULL, false, false),
  ('d81', 'f1', 'Farmacia Salud Total', 'Botiquín OTC', 'Alcohol Antiséptico 70% 500ml', 'Desinfectante de uso externo para botiquín y manos.', 2.40, 'https://images.unsplash.com/photo-1603398938378-e54eab446dde?w=500', true, false, false, NULL, false, false),
  ('d82', 'f1', 'Farmacia Salud Total', 'Botiquín OTC', 'Curitas Nexcare Resistentes al Agua x20', 'Apósitos flexibles estériles para heridas menores.', 3.10, 'https://images.unsplash.com/photo-1603398938378-e54eab446dde?w=500', true, false, false, NULL, false, false),
  ('d83', 'f1', 'Farmacia Salud Total', 'Vitaminas y Alivio', 'Redoxon Vitamina C Efervescente x10', 'Tabletas efervescentes sabor naranja para defensas.', 5.80, 'https://images.unsplash.com/photo-1584308666744-24d5c474f2ae?w=500', true, true, false, NULL, false, false),
  ('d84', 'f1', 'Farmacia Salud Total', 'Bebés y Cuidado', 'Pañales Huggies Active Sec G x24', 'Pañales absorbentes talla G para bebé.', 11.50, 'https://images.unsplash.com/photo-1556228720-195a672e8a03?w=500', true, true, false, NULL, false, false),
  ('d85', 'f1', 'Farmacia Salud Total', 'Bebés y Cuidado', 'Toallas Húmedas Pequeñín Aloe x80', 'Toallitas suaves sin alcohol para piel delicada.', 3.60, 'https://images.unsplash.com/photo-1556228720-195a672e8a03?w=500', true, false, false, NULL, false, false),
  ('d86', 'f1', 'Farmacia Salud Total', 'Bebés y Cuidado', 'Bloqueador Solar Umbrella SPF 50+ 60g', 'Protección solar dermatológica UVA/UVB.', 14.90, 'https://images.unsplash.com/photo-1556228720-195a672e8a03?w=500', true, false, true, '-10%', false, false),

  -- ── FARMACIA f2 (Botica Bienestar — 100% OTC) ────────────────────────────
  ('d87', 'f2', 'Botica Bienestar', 'Alivio y Botiquín', 'Sal de Andrews Sobres x10', 'Antiácido efervescente de venta libre para acidez estomacal.', 3.50, 'https://images.unsplash.com/photo-1550572017-edd951b55104?w=500', true, true, false, NULL, false, false),
  ('d88', 'f2', 'Botica Bienestar', 'Alivio y Botiquín', 'Mentol Chino Ungüento 15g', 'Bálsamo clásico para congestión y dolores musculares.', 2.80, 'https://images.unsplash.com/photo-1603398938378-e54eab446dde?w=500', true, true, false, NULL, false, false),

  -- ── LICORERÍA l1 (Licorería El Roble — 100% +18 Ecuador) ────────────────
  ('d89', 'l1', 'Licorería El Roble', 'Cervezas y Vinos', 'Six Pack Cerveza Pilsener 330ml', '6 latas/botellas Pilsener bien frías. Solo mayores de 18 años.', 7.80, 'https://images.unsplash.com/photo-1535958636474-b021ee887b13?w=500', true, true, true, 'Fría', true, false),
  ('d90', 'l1', 'Licorería El Roble', 'Cervezas y Vinos', 'Six Pack Cerveza Club Premium Verde', '6 botellas de 330ml Club Verde. Exclusivo +18 años.', 9.50, 'https://images.unsplash.com/photo-1535958636474-b021ee887b13?w=500', true, true, false, NULL, true, false),
  ('d91', 'l1', 'Licorería El Roble', 'Cervezas y Vinos', 'Vino Casillero del Diablo Cabernet 750ml', 'Vino tinto chileno reserva. Exclusivo mayores de 18 años.', 15.50, 'https://images.unsplash.com/photo-1510812431401-41d2bd2722f3?w=500', true, true, false, NULL, true, false),
  ('d92', 'l1', 'Licorería El Roble', 'Licores Nacionales', 'Zhumir Pink 700ml', 'Aguardiente ecuatoriano sabor frutos rojos. Solo +18 años.', 11.90, 'https://images.unsplash.com/photo-1514362545857-3bc16c4c7d1b?w=500', true, true, false, NULL, true, false),
  ('d93', 'l1', 'Licorería El Roble', 'Licores Nacionales', 'Ron San Miguel Oro 750ml', 'Ron ecuatoriano añejo tradicional. Exclusivo +18 años.', 13.50, 'https://images.unsplash.com/photo-1514362545857-3bc16c4c7d1b?w=500', true, false, false, NULL, true, false),
  ('d94', 'l1', 'Licorería El Roble', 'Licores Nacionales', 'Combo Switch 1.5L + Hielo 3kg', 'Bebida lista sabor maracuyá + bolsa de hielo. Solo +18 años.', 6.50, 'https://images.unsplash.com/photo-1551024709-8f23befc6f87?w=500', true, true, true, 'Combo', true, false),

  -- ── LICORERÍA l2 (Bodega Nocturna — 100% +18) ───────────────────────────
  ('d95', 'l2', 'Bodega Nocturna', 'Cervezas y Cócteles', 'Six Pack Cerveza Corona Extra 355ml', '6 botellas Corona Extra + 4 limones. Solo +18 años.', 12.90, 'https://images.unsplash.com/photo-1535958636474-b021ee887b13?w=500', true, true, false, NULL, true, false),
  ('d96', 'l2', 'Bodega Nocturna', 'Reserva y Mixers', 'Johnnie Walker Red Label 750ml', 'Whisky escocés clásico + hielo opcional. Solo +18 años.', 26.50, 'https://images.unsplash.com/photo-1527281400683-1aae777175f8?w=500', true, true, false, NULL, true, false),
  ('d97', 'l2', 'Bodega Nocturna', 'Reserva y Mixers', 'Ron Abuelo Añejo 750ml + Coca-Cola 1.5L', 'Combo ron añejo + gaseosa cola. Exclusivo mayores de 18 años.', 22.00, 'https://images.unsplash.com/photo-1514362545857-3bc16c4c7d1b?w=500', true, true, true, 'Combo', true, false)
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
  is_age_restricted     = EXCLUDED.is_age_restricted,
  requires_prescription = false;

COMMIT;
