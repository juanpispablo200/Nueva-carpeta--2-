-- ============================================================================
-- Jagoo — Migración Paso 1: Direcciones manuales con lat/lng, coordenadas de
-- entrega en pedidos, zona base y ubicación en vivo del repartidor + RLS.
-- ============================================================================

-- 1. Columnas lat, lng y reference en public.addresses
ALTER TABLE public.addresses
  ADD COLUMN IF NOT EXISTS reference text DEFAULT '' NOT NULL,
  ADD COLUMN IF NOT EXISTS lat double precision,
  ADD COLUMN IF NOT EXISTS lng double precision;

-- 2. Columnas de punto exacto de entrega en public.orders
ALTER TABLE public.orders
  ADD COLUMN IF NOT EXISTS delivery_lat double precision,
  ADD COLUMN IF NOT EXISTS delivery_lng double precision,
  ADD COLUMN IF NOT EXISTS delivery_reference text;

-- 3. Coordenadas de negocios (para que el repartidor navegue al negocio primero)
ALTER TABLE public.restaurants
  ADD COLUMN IF NOT EXISTS lat double precision,
  ADD COLUMN IF NOT EXISTS lng double precision;

-- Coordenadas por defecto en Loja, Ecuador para negocios existentes sin pin
UPDATE public.restaurants
SET lat = -3.9931, lng = -79.2042
WHERE lat IS NULL OR lng IS NULL;

-- 4. Zona base y ubicación del repartidor en public.profiles
ALTER TABLE public.profiles
  ADD COLUMN IF NOT EXISTS current_lat double precision,
  ADD COLUMN IF NOT EXISTS current_lng double precision,
  ADD COLUMN IF NOT EXISTS location_updated_at timestamptz,
  ADD COLUMN IF NOT EXISTS base_zone_lat double precision,
  ADD COLUMN IF NOT EXISTS base_zone_lng double precision,
  ADD COLUMN IF NOT EXISTS base_zone_label text;

-- 5. Tabla dedicada de ubicación en vivo del repartidor (evita exponer datos
--    personales de profiles como cédula o correo a clientes en Realtime)
CREATE TABLE IF NOT EXISTS public.driver_live_locations (
  driver_id uuid PRIMARY KEY REFERENCES public.profiles(id) ON DELETE CASCADE,
  lat double precision NOT NULL,
  lng double precision NOT NULL,
  heading double precision,
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.driver_live_locations ENABLE ROW LEVEL SECURITY;

-- Índices para consultas rápidas de direcciones, pedidos activos y ubicación
CREATE INDEX IF NOT EXISTS idx_addresses_user_primary
  ON public.addresses (user_id, is_primary DESC, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_orders_driver_active
  ON public.orders (repartidor_id, status)
  WHERE status IN ('accepted', 'preparing', 'ready', 'on_the_way');

CREATE INDEX IF NOT EXISTS idx_orders_courier_active
  ON public.orders (courier_id, status)
  WHERE status IN ('accepted', 'preparing', 'ready', 'on_the_way');

CREATE INDEX IF NOT EXISTS idx_driver_live_updated
  ON public.driver_live_locations (updated_at DESC);

-- 6. Políticas RLS en public.addresses (solo el dueño ve, crea, edita y elimina)
DROP POLICY IF EXISTS addresses_select_own ON public.addresses;
CREATE POLICY addresses_select_own ON public.addresses
  FOR SELECT USING (user_id = auth.uid() OR public.get_my_role() = 'admin');

DROP POLICY IF EXISTS addresses_insert_own ON public.addresses;
CREATE POLICY addresses_insert_own ON public.addresses
  FOR INSERT WITH CHECK (user_id = auth.uid());

DROP POLICY IF EXISTS addresses_update_own ON public.addresses;
CREATE POLICY addresses_update_own ON public.addresses
  FOR UPDATE USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());

DROP POLICY IF EXISTS addresses_delete_own ON public.addresses;
CREATE POLICY addresses_delete_own ON public.addresses
  FOR DELETE USING (user_id = auth.uid() OR public.get_my_role() = 'admin');

-- 7. Política RLS en public.orders: repartidor solo ve pedidos asignados/aceptados por él
DROP POLICY IF EXISTS orders_select ON public.orders;
CREATE POLICY orders_select ON public.orders
  FOR SELECT USING (
    public.get_my_role() = 'admin'
    OR customer_id = auth.uid()
    OR courier_id = auth.uid()
    OR repartidor_id = auth.uid()
    OR (
      restaurant_id IN (SELECT id FROM public.restaurants WHERE owner_id = auth.uid())
      AND (
        payment_method = 'cash'
        OR payment_status = 'verified'
        OR prescription_status = 'pending'
      )
    )
  );

-- 8. Políticas RLS en public.driver_live_locations:
--    - Repartidor actualiza solo su propia ubicación.
--    - Cliente solo ve la ubicación del repartidor de su pedido activo.
--    - Admin ve todo.
DROP POLICY IF EXISTS driver_live_select ON public.driver_live_locations;
CREATE POLICY driver_live_select ON public.driver_live_locations
  FOR SELECT USING (
    driver_id = auth.uid()
    OR public.get_my_role() = 'admin'
    OR EXISTS (
      SELECT 1 FROM public.orders o
      WHERE o.customer_id = auth.uid()
        AND (o.repartidor_id = driver_live_locations.driver_id OR o.courier_id = driver_live_locations.driver_id)
        AND o.status IN ('accepted', 'preparing', 'ready', 'on_the_way')
    )
  );

DROP POLICY IF EXISTS driver_live_upsert_own ON public.driver_live_locations;
CREATE POLICY driver_live_upsert_own ON public.driver_live_locations
  FOR INSERT WITH CHECK (
    driver_id = auth.uid() AND public.get_my_role() = 'repartidor'
  );

DROP POLICY IF EXISTS driver_live_update_own ON public.driver_live_locations;
CREATE POLICY driver_live_update_own ON public.driver_live_locations
  FOR UPDATE USING (
    driver_id = auth.uid() AND public.get_my_role() = 'repartidor'
  ) WITH CHECK (
    driver_id = auth.uid() AND public.get_my_role() = 'repartidor'
  );

-- Habilitar Realtime para seguimiento en vivo del repartidor
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime'
      AND schemaname = 'public'
      AND tablename = 'driver_live_locations'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.driver_live_locations;
  END IF;
END $$;

-- 9. Extender create_order con coordenadas opcionales de entrega (100% retrocompatible)
CREATE OR REPLACE FUNCTION public.create_order(
  p_restaurant_id text,
  p_items jsonb,
  p_delivery_address text,
  p_zone_id uuid DEFAULT NULL::uuid,
  p_payment_method text DEFAULT 'cash'::text,
  p_cash_tendered numeric DEFAULT NULL::numeric,
  p_coupon_code text DEFAULT NULL::text,
  p_prescription_path text DEFAULT NULL::text,
  p_age_confirmed boolean DEFAULT false,
  p_delivery_lat double precision DEFAULT NULL::double precision,
  p_delivery_lng double precision DEFAULT NULL::double precision,
  p_delivery_reference text DEFAULT NULL::text
)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public'
AS $function$
DECLARE
  v_uid          uuid := auth.uid();
  v_prof         public.profiles%ROWTYPE;
  v_rest         public.restaurants%ROWTYPE;
  v_item         record;
  v_dish         public.dishes%ROWTYPE;
  v_subtotal     numeric(10,2) := 0;
  v_fee          numeric(10,2) := 0;
  v_discount     numeric(10,2) := 0;
  v_promo        numeric(10,2) := 0;
  v_promo_pct    integer := 0;
  v_total        numeric(10,2);
  v_cash_paid    numeric(10,2);
  v_change       numeric(10,2);
  v_age_req      boolean := false;
  v_rx_req       boolean := false;
  v_zone         public.delivery_zones%ROWTYPE;
  v_zone_name    text;
  v_has_zones    boolean;
  v_pct          record;
  v_biz_amt      numeric(10,2);
  v_drv_amt      numeric(10,2);
  v_plat_amt     numeric(10,2);
  v_timeout      integer;
  v_deadline     timestamptz;
  v_order_id     uuid;
BEGIN
  IF v_uid IS NULL THEN RAISE EXCEPTION 'NO_AUTENTICADO'; END IF;

  SELECT * INTO v_prof FROM public.profiles WHERE id = v_uid;
  IF NOT FOUND OR v_prof.role <> 'customer' OR COALESCE(v_prof.is_active, true) = false THEN
    RAISE EXCEPTION 'CUENTA_NO_VALIDA';
  END IF;

  IF p_payment_method IS NULL OR p_payment_method NOT IN ('cash', 'transfer') THEN
    RAISE EXCEPTION 'METODO_PAGO_INVALIDO';
  END IF;

  SELECT * INTO v_rest FROM public.restaurants WHERE id = p_restaurant_id;
  IF NOT FOUND OR NOT v_rest.is_active THEN RAISE EXCEPTION 'NEGOCIO_NO_DISPONIBLE'; END IF;
  IF NOT v_rest.is_open THEN RAISE EXCEPTION 'NEGOCIO_CERRADO'; END IF;

  IF p_items IS NULL OR jsonb_typeof(p_items) <> 'array' OR jsonb_array_length(p_items) = 0 THEN
    RAISE EXCEPTION 'CARRITO_VACIO';
  END IF;

  FOR v_item IN
    SELECT * FROM jsonb_to_recordset(p_items)
      AS x(dish_id text, quantity integer, unit_price numeric)
  LOOP
    SELECT * INTO v_dish FROM public.dishes
     WHERE id = v_item.dish_id AND restaurant_id = p_restaurant_id
       AND deleted_at IS NULL AND is_available;
    IF NOT FOUND THEN RAISE EXCEPTION 'PRODUCTO_NO_DISPONIBLE'; END IF;
    IF v_dish.requires_prescription THEN RAISE EXCEPTION 'PRODUCTO_NO_DISPONIBLE'; END IF;
    IF v_item.quantity IS NULL OR v_item.quantity < 1 OR v_item.quantity > 50 THEN
      RAISE EXCEPTION 'CANTIDAD_INVALIDA';
    END IF;
    IF v_item.unit_price IS NULL OR v_item.unit_price < v_dish.price THEN
      RAISE EXCEPTION 'PRECIO_INVALIDO';
    END IF;
    v_subtotal := v_subtotal + round(v_item.unit_price * v_item.quantity, 2);
    IF v_dish.is_age_restricted     THEN v_age_req := true; END IF;
    IF v_dish.requires_prescription THEN v_rx_req  := true; END IF;
  END LOOP;

  IF v_age_req THEN
    IF v_prof.birth_date IS NULL THEN RAISE EXCEPTION 'EDAD_NO_VERIFICADA'; END IF;
    IF NOT public.is_adult(v_prof.birth_date) THEN RAISE EXCEPTION 'MENOR_DE_EDAD'; END IF;
    IF NOT COALESCE(p_age_confirmed, false) THEN RAISE EXCEPTION 'EDAD_NO_CONFIRMADA'; END IF;
  END IF;

  IF v_rx_req THEN
    IF p_prescription_path IS NULL
       OR left(p_prescription_path, length(v_uid::text) + 1) <> v_uid::text || '/' THEN
      RAISE EXCEPTION 'RECETA_REQUERIDA';
    END IF;
  END IF;

  SELECT EXISTS (SELECT 1 FROM public.delivery_zones WHERE is_active) INTO v_has_zones;
  IF v_has_zones THEN
    IF p_zone_id IS NULL THEN RAISE EXCEPTION 'ZONA_REQUERIDA'; END IF;
    SELECT * INTO v_zone FROM public.delivery_zones WHERE id = p_zone_id AND is_active;
    IF NOT FOUND THEN RAISE EXCEPTION 'ZONA_INVALIDA'; END IF;
    v_fee := v_zone.fee;
    v_zone_name := v_zone.name;
  ELSE
    v_fee := v_rest.delivery_fee;
    IF v_fee IS NULL THEN
      SELECT COALESCE((SELECT value::numeric FROM public.settings WHERE key = 'default_delivery_fee'), 0) INTO v_fee;
    END IF;
  END IF;

  v_promo_pct := public._active_promo_percent(p_restaurant_id);
  IF v_promo_pct > 0 THEN
    v_promo := round(v_subtotal * v_promo_pct / 100, 2);
  END IF;

  IF p_coupon_code IS NOT NULL AND length(trim(p_coupon_code)) > 0 THEN
    SELECT c.discount INTO v_discount FROM public.validate_coupon(trim(p_coupon_code), v_subtotal - v_promo + v_fee) c;
  END IF;

  SELECT * INTO v_pct FROM public.get_split_pcts(v_rest.business_type);
  v_biz_amt  := round((v_subtotal - v_promo) * v_pct.pct_negocio / 100, 2);
  v_drv_amt  := round((v_subtotal - v_promo) * v_pct.pct_driver  / 100, 2) + v_fee;
  v_discount := LEAST(
    COALESCE(v_discount, 0),
    GREATEST((v_subtotal - v_promo + v_fee) - v_biz_amt - v_drv_amt, 0)
  );

  v_total    := GREATEST(v_subtotal - v_promo + v_fee - v_discount, 0);
  v_plat_amt := GREATEST(v_total - v_biz_amt - v_drv_amt, 0);

  IF p_payment_method = 'cash' THEN
    v_cash_paid := CASE
      WHEN p_cash_tendered IS NULL OR p_cash_tendered < v_total THEN v_total
      ELSE p_cash_tendered
    END;
    v_change := round(v_cash_paid - v_total, 2);
  END IF;

  IF p_payment_method = 'transfer' THEN
    SELECT COALESCE((SELECT value::integer FROM public.settings WHERE key = 'transfer_timeout_minutes'), 30)
      INTO v_timeout;
    v_deadline := now() + make_interval(mins => v_timeout);
  END IF;

  INSERT INTO public.orders (
    customer_id, restaurant_id, restaurant_name, restaurant_logo_url,
    subtotal, delivery_fee, discount, total, status, delivery_address,
    delivery_lat, delivery_lng, delivery_reference,
    business_type, delivery_zone_name,
    payment_method, payment_status, cash_tendered, change_due, transfer_deadline,
    age_check_required, prescription_required, prescription_status, prescription_path,
    business_amount, driver_amount, platform_amount
  ) VALUES (
    v_uid, v_rest.id, v_rest.name, COALESCE(v_rest.logo_url, ''),
    v_subtotal, v_fee, v_promo + v_discount, v_total, 'pending', p_delivery_address,
    p_delivery_lat, p_delivery_lng, p_delivery_reference,
    v_rest.business_type, v_zone_name,
    p_payment_method, 'pending', v_cash_paid, v_change, v_deadline,
    v_age_req, v_rx_req, CASE WHEN v_rx_req THEN 'pending' ELSE 'none' END,
    CASE WHEN v_rx_req THEN p_prescription_path ELSE NULL END,
    v_biz_amt, v_drv_amt, v_plat_amt
  ) RETURNING id INTO v_order_id;

  INSERT INTO public.order_items
    (order_id, dish_id, dish_name, unit_price, quantity, selected_options_json, special_instructions)
  SELECT v_order_id, d.id, d.name, x.unit_price, x.quantity,
         COALESCE(x.selected_options_json, '[]'::jsonb), COALESCE(x.special_instructions, '')
    FROM jsonb_to_recordset(p_items)
      AS x(dish_id text, quantity integer, unit_price numeric,
           selected_options_json jsonb, special_instructions text)
    JOIN public.dishes d ON d.id = x.dish_id AND d.restaurant_id = p_restaurant_id;

  IF p_coupon_code IS NOT NULL AND length(trim(p_coupon_code)) > 0 THEN
    PERFORM public.apply_coupon(trim(p_coupon_code), v_order_id);
  END IF;

  RETURN jsonb_build_object(
    'order_id',          v_order_id,
    'subtotal',          v_subtotal,
    'delivery_fee',      v_fee,
    'discount',          v_promo + v_discount,
    'promo_discount',    v_promo,
    'total',             v_total,
    'change_due',        v_change,
    'transfer_deadline', v_deadline,
    'age_check_required', v_age_req,
    'prescription_required', v_rx_req
  );
END;
$function$;
