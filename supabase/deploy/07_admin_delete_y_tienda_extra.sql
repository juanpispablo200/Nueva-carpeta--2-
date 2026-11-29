-- ============================================================================
-- JAGOO - PASO 7:
--   1) Activa los botones "Eliminar" de Usuarios y Negocios en el panel Admin
--      (admin_delete_users + admin_delete_restaurant + restaurants.deleted_at)
--   2) Agrega productos cotidianos extra en Tienda (papel higiénico, abarrotes),
--      Farmacia OTC y Licorería (+18) con fotos reales.
-- Idempotente: puedes ejecutarlo en Supabase SQL Editor sin riesgo.
-- ============================================================================
BEGIN;

SET client_encoding = 'UTF8';

-- ── 1. Borrado seguro desde Admin ───────────────────────────────────────────
ALTER TABLE public.restaurants
  ADD COLUMN IF NOT EXISTS deleted_at timestamptz NULL;

CREATE INDEX IF NOT EXISTS idx_restaurants_deleted_at
  ON public.restaurants (deleted_at)
  WHERE deleted_at IS NULL;

CREATE OR REPLACE FUNCTION public.admin_delete_restaurant(p_restaurant_id text)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_caller_id uuid := auth.uid();
  v_caller_role text;
  v_rest public.restaurants%ROWTYPE;
  v_has_orders boolean;
  v_owner_id uuid;
  v_owner_role text;
  v_other_restaurants integer;
  v_mode text;
BEGIN
  IF v_caller_id IS NULL THEN
    RAISE EXCEPTION 'No autenticado';
  END IF;

  SELECT role INTO v_caller_role
  FROM public.profiles
  WHERE id = v_caller_id AND is_active = true;

  IF v_caller_role IS DISTINCT FROM 'admin' THEN
    RAISE EXCEPTION 'Acceso denegado: solo administradores pueden eliminar negocios';
  END IF;

  SELECT * INTO v_rest
  FROM public.restaurants
  WHERE id = p_restaurant_id AND deleted_at IS NULL;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Negocio no encontrado o ya eliminado';
  END IF;

  v_owner_id := v_rest.owner_id;

  SELECT EXISTS (
    SELECT 1 FROM public.orders WHERE restaurant_id = p_restaurant_id
  ) INTO v_has_orders;

  DELETE FROM public.dishes WHERE restaurant_id = p_restaurant_id;
  DELETE FROM public.menu_sections WHERE restaurant_id = p_restaurant_id;
  DELETE FROM public.promotions WHERE restaurant_id = p_restaurant_id;
  DELETE FROM public.favorites WHERE restaurant_id = p_restaurant_id;

  IF v_has_orders THEN
    UPDATE public.restaurants
    SET deleted_at = now(),
        is_active = false,
        is_open = false,
        owner_id = NULL
    WHERE id = p_restaurant_id;
    v_mode := 'soft_deleted';
  ELSE
    DELETE FROM public.restaurants WHERE id = p_restaurant_id;
    v_mode := 'hard_deleted';
  END IF;

  IF v_owner_id IS NOT NULL AND v_owner_id <> v_caller_id THEN
    SELECT role INTO v_owner_role FROM public.profiles WHERE id = v_owner_id;
    SELECT count(*) INTO v_other_restaurants
    FROM public.restaurants
    WHERE owner_id = v_owner_id AND id <> p_restaurant_id AND deleted_at IS NULL;

    IF v_owner_role = 'restaurant' AND v_other_restaurants = 0 THEN
      UPDATE public.payment_proofs SET verified_by = NULL WHERE verified_by = v_owner_id;
      UPDATE public.ratings SET courier_id = NULL WHERE courier_id = v_owner_id;
      DELETE FROM public.profiles WHERE id = v_owner_id;
      DELETE FROM auth.users WHERE id = v_owner_id;
    END IF;
  END IF;

  INSERT INTO public.audit_log (user_id, action, table_name, record_id, old_data, new_data)
  VALUES (
    v_caller_id,
    'delete',
    'restaurants',
    p_restaurant_id,
    to_jsonb(v_rest),
    jsonb_build_object('mode', v_mode, 'deleted_at', now(), 'owner_removed', v_owner_id)
  );

  RETURN jsonb_build_object(
    'ok', true,
    'mode', v_mode,
    'restaurant_name', v_rest.name
  );
END;
$$;

REVOKE ALL ON FUNCTION public.admin_delete_restaurant(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.admin_delete_restaurant(text) TO authenticated;

CREATE OR REPLACE FUNCTION public.admin_delete_users(p_user_ids uuid[])
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_caller_id uuid := auth.uid();
  v_caller_role text;
  v_remaining_admins integer;
  v_owned_business text;
  v_uid uuid;
  v_prof public.profiles%ROWTYPE;
  v_deleted_count integer := 0;
BEGIN
  IF v_caller_id IS NULL THEN
    RAISE EXCEPTION 'No autenticado';
  END IF;

  SELECT role INTO v_caller_role
  FROM public.profiles
  WHERE id = v_caller_id AND is_active = true;

  IF v_caller_role IS DISTINCT FROM 'admin' THEN
    RAISE EXCEPTION 'Acceso denegado: solo administradores pueden eliminar usuarios';
  END IF;

  IF p_user_ids IS NULL OR array_length(p_user_ids, 1) IS NULL THEN
    RAISE EXCEPTION 'No se seleccionaron usuarios';
  END IF;

  IF v_caller_id = ANY(p_user_ids) THEN
    RAISE EXCEPTION 'No puedes eliminarte a ti mismo';
  END IF;

  SELECT count(*) INTO v_remaining_admins
  FROM public.profiles
  WHERE role = 'admin'
    AND is_active = true
    AND NOT (id = ANY(p_user_ids));

  IF v_remaining_admins < 1 THEN
    RAISE EXCEPTION 'No se puede eliminar al último administrador';
  END IF;

  SELECT r.name INTO v_owned_business
  FROM public.restaurants r
  WHERE r.owner_id = ANY(p_user_ids)
    AND r.deleted_at IS NULL
  LIMIT 1;

  IF v_owned_business IS NOT NULL THEN
    RAISE EXCEPTION 'El usuario es dueño del negocio "%". Desvincúlalo primero.', v_owned_business;
  END IF;

  FOREACH v_uid IN ARRAY p_user_ids LOOP
    SELECT * INTO v_prof FROM public.profiles WHERE id = v_uid;
    IF FOUND THEN
      UPDATE public.payment_proofs SET verified_by = NULL WHERE verified_by = v_uid;
      UPDATE public.ratings SET courier_id = NULL WHERE courier_id = v_uid;

      INSERT INTO public.audit_log (user_id, action, table_name, record_id, old_data, new_data)
      VALUES (
        v_caller_id,
        'delete',
        'profiles',
        v_uid::text,
        to_jsonb(v_prof),
        NULL
      );

      DELETE FROM public.profiles WHERE id = v_uid;
      DELETE FROM auth.users WHERE id = v_uid;
      v_deleted_count := v_deleted_count + 1;
    END IF;
  END LOOP;

  RETURN jsonb_build_object(
    'ok', true,
    'deleted_count', v_deleted_count
  );
END;
$$;

REVOKE ALL ON FUNCTION public.admin_delete_users(uuid[]) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.admin_delete_users(uuid[]) TO authenticated;

-- ── 2. Productos cotidianos extra (Tienda, Farmacia OTC, Licorería +18) ─────
INSERT INTO public.menu_sections (id, restaurant_id, name, sort_order, is_active) VALUES
  ('ms_t1_3', 't1', 'Aseo y Hogar', 3, true)
ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name, sort_order = EXCLUDED.sort_order, is_active = true;

INSERT INTO public.dishes (
  id, restaurant_id, restaurant_name, section_name, name, description,
  price, image_url, is_available, is_popular, is_offer, offer_badge,
  is_age_restricted, requires_prescription
) VALUES
  -- Tienda (hogar y despensa)
  ('d46', 't1', 'Mini Market La Esquina', 'Aseo y Hogar', 'Papel Higiénico Doble Hoja x4', 'Paquete de 4 rollos ultra suaves para el hogar.', 3.25, 'https://images.unsplash.com/photo-1584556812952-905ffd0c611a?w=500', true, true, false, NULL, false, false),
  ('d47', 't1', 'Mini Market La Esquina', 'Aseo y Hogar', 'Detergente Líquido Ropa 1L', 'Limpieza profunda y aroma fresco para ropa blanca y de color.', 4.50, 'https://images.unsplash.com/photo-1583947215259-38e31be8751f?w=500', true, false, true, '-10%', false, false),
  ('d48', 't1', 'Mini Market La Esquina', 'Despensa Diaria', 'Arroz Blanco Envejecido 2kg', 'Grano largo seleccionado para tus comidas diarias.', 2.80, 'https://images.unsplash.com/photo-1586201375761-83865001e31c?w=500', true, true, false, NULL, false, false),
  ('d49', 't1', 'Mini Market La Esquina', 'Despensa Diaria', 'Aceite Vegetal 1L', 'Aceite 100% vegetal ideal para freír y cocinar.', 2.95, 'https://images.unsplash.com/photo-1474979266404-7eaacbcd87c5?w=500', true, false, false, NULL, false, false),
  ('d50', 't2', 'Despensa Express 24/7', 'Frescos y Pan', 'Huevos Frescos Cubeta x12', 'Docena de huevos frescos de granja seleccionados.', 2.60, 'https://images.unsplash.com/photo-1506976785307-8732e854ad03?w=500', true, true, false, NULL, false, false),

  -- Farmacia OTC extra (solo venta libre)
  ('d51', 'f1', 'Farmacia Salud Total', 'Botiquín OTC', 'Alcohol Antiséptico 250ml', 'Alcohol al 70% de uso externo para desinfección.', 1.90, 'https://images.unsplash.com/photo-1584483766114-2cea6facdf57?w=500', true, true, false, NULL, false, false),
  ('d52', 'f2', 'Botica Bienestar', 'Cuidado y Salud', 'Protector Solar FPS 50+ 100ml', 'Protección UVA/UVB toque seco de uso diario (venta libre).', 14.50, 'https://images.unsplash.com/photo-1556228578-0d85b1a4d571?w=500', true, true, true, 'Nuevo', false, false),

  -- Licorería +18 extra
  ('d53', 'l1', 'Licorería El Roble', 'Cervezas y Vinos', 'Six Pack Cerveza Rubia 330ml', '6 latas bien frías listas para tu reunión. Solo mayores de 18 años.', 7.50, 'https://images.unsplash.com/photo-1535958636474-b021ee887b13?w=500', true, true, false, NULL, true, false),
  ('d54', 'l2', 'Bodega Nocturna', 'Reserva y Mixers', 'Tequila Reposado 750ml', '100% agave reposado en barrica. Venta exclusiva +18 años.', 26.00, 'https://images.unsplash.com/photo-1514362545857-3bc16c4c7d1b?w=500', true, false, false, NULL, true, false)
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

COMMIT;

NOTIFY pgrst, 'reload schema';

SELECT 'PASO 7 OK: borrado admin y productos extra listos' AS resultado;
