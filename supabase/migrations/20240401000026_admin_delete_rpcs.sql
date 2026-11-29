-- ============================================================================
-- 20240401000026_admin_delete_rpcs.sql
-- Borrado seguro de negocios (con soft-delete si tienen pedidos) y usuarios,
-- validando rol admin en backend y registrando cada acción en audit_log.
-- ============================================================================

-- 1. Soporte de borrado lógico en restaurants para preservar pedidos históricos
ALTER TABLE public.restaurants
  ADD COLUMN IF NOT EXISTS deleted_at timestamptz NULL;

CREATE INDEX IF NOT EXISTS idx_restaurants_deleted_at
  ON public.restaurants (deleted_at)
  WHERE deleted_at IS NULL;

-- 2. RPC segura: eliminar negocio (catálogo + usuario vinculado si aplica)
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

  -- Borrar catálogo y promociones vinculadas
  DELETE FROM public.dishes WHERE restaurant_id = p_restaurant_id;
  DELETE FROM public.menu_sections WHERE restaurant_id = p_restaurant_id;
  DELETE FROM public.promotions WHERE restaurant_id = p_restaurant_id;
  DELETE FROM public.favorites WHERE restaurant_id = p_restaurant_id;

  IF v_has_orders THEN
    -- Borrado lógico para no romper pedidos históricos, reportes ni auditoría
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

  -- Si tenía un usuario dueño exclusivo de rol restaurant, eliminarlo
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

  -- Registro en auditoría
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

-- 3. RPC segura: eliminar uno o varios usuarios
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

NOTIFY pgrst, 'reload schema';
