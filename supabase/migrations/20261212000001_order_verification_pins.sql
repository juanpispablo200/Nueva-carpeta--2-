-- ============================================================================
-- Jagoo — Migración: Sistema de PIN de validación (recogida y entrega)
--  • Al crear cada pedido se generan dos códigos aleatorios de 4 dígitos
--    (pickup_pin y delivery_pin) en public.order_pins (RLS cerrada).
--  • El repartidor solo puede consultar pickup_pin de sus pedidos asignados.
--  • El cliente solo puede consultar delivery_pin de sus propios pedidos.
--  • Validación obligatoria en el servidor (RPCs SECURITY DEFINER).
--  • Máximo 3 intentos fallidos por etapa; luego bloquea y notifica al admin.
--  • Auditoría completa en public.order_pin_audit y public.audit_log.
-- ============================================================================

-- 1. Columnas no sensibles de estado PIN en public.orders (protegidas por guard_order_columns)
ALTER TABLE public.orders
  ADD COLUMN IF NOT EXISTS pickup_pin_verified_at   timestamptz,
  ADD COLUMN IF NOT EXISTS delivery_pin_verified_at timestamptz,
  ADD COLUMN IF NOT EXISTS pickup_pin_locked        boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS delivery_pin_locked      boolean NOT NULL DEFAULT false;

-- 2. Tabla aislada de PINs (nadie fuera de los RPCs o admin puede leerla)
CREATE TABLE IF NOT EXISTS public.order_pins (
  order_id              uuid PRIMARY KEY REFERENCES public.orders(id) ON DELETE CASCADE,
  pickup_pin            text NOT NULL CHECK (pickup_pin ~ '^[0-9]{4}$'),
  delivery_pin          text NOT NULL CHECK (delivery_pin ~ '^[0-9]{4}$'),
  pickup_attempts       integer NOT NULL DEFAULT 0,
  delivery_attempts     integer NOT NULL DEFAULT 0,
  pickup_locked         boolean NOT NULL DEFAULT false,
  delivery_locked       boolean NOT NULL DEFAULT false,
  pickup_verified_at    timestamptz,
  pickup_verified_by    uuid REFERENCES public.profiles(id) ON DELETE SET NULL,
  delivery_verified_at  timestamptz,
  delivery_verified_by  uuid REFERENCES public.profiles(id) ON DELETE SET NULL,
  created_at            timestamptz NOT NULL DEFAULT now(),
  updated_at            timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.order_pins ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.order_pins FROM PUBLIC, anon, authenticated;

-- 3. Tabla dedicada de auditoría de validaciones de PIN
CREATE TABLE IF NOT EXISTS public.order_pin_audit (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  order_id        uuid NOT NULL REFERENCES public.orders(id) ON DELETE CASCADE,
  stage           text NOT NULL CHECK (stage IN ('pickup', 'delivery')),
  actor_id        uuid REFERENCES public.profiles(id) ON DELETE SET NULL,
  actor_role      text,
  attempt_number  integer NOT NULL,
  result          text NOT NULL CHECK (result IN ('success', 'invalid', 'locked', 'blocked')),
  note            text,
  created_at      timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_order_pin_audit_order
  ON public.order_pin_audit (order_id, created_at DESC);

ALTER TABLE public.order_pin_audit ENABLE ROW LEVEL SECURITY;
REVOKE INSERT, UPDATE, DELETE ON public.order_pin_audit FROM PUBLIC, anon, authenticated;
DROP POLICY IF EXISTS order_pin_audit_admin_select ON public.order_pin_audit;
CREATE POLICY order_pin_audit_admin_select ON public.order_pin_audit
  FOR SELECT USING (public.get_my_role() = 'admin');

-- 4. Tabla de notificaciones para el administrador (bloqueos por 3 intentos fallidos, etc.)
CREATE TABLE IF NOT EXISTS public.admin_notifications (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  type        text NOT NULL,
  order_id    uuid REFERENCES public.orders(id) ON DELETE CASCADE,
  title       text NOT NULL,
  message     text NOT NULL,
  is_read     boolean NOT NULL DEFAULT false,
  created_at  timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_admin_notifications_unread
  ON public.admin_notifications (is_read, created_at DESC);

ALTER TABLE public.admin_notifications ENABLE ROW LEVEL SECURITY;
REVOKE INSERT, DELETE ON public.admin_notifications FROM PUBLIC, anon, authenticated;
DROP POLICY IF EXISTS admin_notifications_admin_select ON public.admin_notifications;
CREATE POLICY admin_notifications_admin_select ON public.admin_notifications
  FOR SELECT USING (public.get_my_role() = 'admin');
DROP POLICY IF EXISTS admin_notifications_admin_update ON public.admin_notifications;
CREATE POLICY admin_notifications_admin_update ON public.admin_notifications
  FOR UPDATE USING (public.get_my_role() = 'admin')
  WITH CHECK (public.get_my_role() = 'admin');

-- 5. Generación automática de ambos PINs de 4 dígitos al crear cada pedido
CREATE OR REPLACE FUNCTION public._random_pin4()
RETURNS text
LANGUAGE sql
SET search_path = public, pg_temp
AS $$
  SELECT lpad((floor(random() * 10000))::int::text, 4, '0');
$$;

CREATE OR REPLACE FUNCTION public.generate_order_pins_on_insert()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
  v_pickup   text;
  v_delivery text;
BEGIN
  v_pickup   := public._random_pin4();
  v_delivery := public._random_pin4();
  WHILE v_delivery = v_pickup LOOP
    v_delivery := public._random_pin4();
  END LOOP;

  INSERT INTO public.order_pins (order_id, pickup_pin, delivery_pin)
  VALUES (NEW.id, v_pickup, v_delivery)
  ON CONFLICT (order_id) DO NOTHING;

  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_orders_generate_pins ON public.orders;
CREATE TRIGGER trg_orders_generate_pins
  AFTER INSERT ON public.orders
  FOR EACH ROW EXECUTE FUNCTION public.generate_order_pins_on_insert();

-- Backfill seguro para pedidos existentes sin registro en order_pins
INSERT INTO public.order_pins (order_id, pickup_pin, delivery_pin)
SELECT o.id, public._random_pin4(), public._random_pin4()
  FROM public.orders o
 WHERE NOT EXISTS (SELECT 1 FROM public.order_pins p WHERE p.order_id = o.id);

-- 6. Transiciones y reglas de negocio actualizadas (bloqueo en BD si falta PIN)
INSERT INTO public.order_transitions (actor_role, from_status, to_status) VALUES
  ('restaurant', 'ready', 'picked_up')
ON CONFLICT DO NOTHING;

CREATE OR REPLACE FUNCTION public.validate_order_status_transition()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public', 'pg_temp'
AS $$
DECLARE
  user_role text;
BEGIN
  IF NEW.status = OLD.status THEN RETURN NEW; END IF;
  IF auth.uid() IS NULL THEN RETURN NEW; END IF;

  SELECT role INTO user_role FROM public.profiles WHERE id = auth.uid();

  IF user_role = 'admin' THEN RETURN NEW; END IF;

  IF user_role = 'restaurant' THEN
    IF (OLD.status = 'pending'   AND NEW.status IN ('accepted', 'preparing')) OR
       (OLD.status = 'accepted'  AND NEW.status IN ('preparing', 'ready'))    OR
       (OLD.status = 'preparing' AND NEW.status = 'ready')                    OR
       (OLD.status = 'ready'     AND NEW.status = 'picked_up'  AND NEW.pickup_pin_verified_at IS NOT NULL) OR
       (OLD.status = 'picked_up' AND NEW.status = 'on_the_way' AND NEW.pickup_pin_verified_at IS NOT NULL) OR
       (NEW.status = 'cancelled') THEN
      RETURN NEW;
    END IF;
    RAISE EXCEPTION 'Transición no permitida: % → % para rol restaurant', OLD.status, NEW.status;
  END IF;

  IF user_role = 'repartidor' THEN
    IF (OLD.status = 'ready'      AND NEW.status = 'picked_up'  AND NEW.pickup_pin_verified_at IS NOT NULL) OR
       (OLD.status = 'picked_up'  AND NEW.status = 'on_the_way' AND NEW.pickup_pin_verified_at IS NOT NULL) OR
       (OLD.status = 'on_the_way' AND NEW.status = 'delivered'  AND NEW.delivery_pin_verified_at IS NOT NULL) THEN
      RETURN NEW;
    END IF;
    RAISE EXCEPTION 'Transición no permitida: % → % para rol repartidor', OLD.status, NEW.status;
  END IF;

  IF user_role = 'customer' AND OLD.status = 'pending' AND NEW.status = 'cancelled' THEN
    RETURN NEW;
  END IF;

  RAISE EXCEPTION 'Rol % no autorizado para cambiar estados', COALESCE(user_role, 'anónimo');
END;
$$;

CREATE OR REPLACE FUNCTION public.enforce_order_business_rules()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO 'public', 'pg_temp'
AS $$
BEGIN
  IF NEW.status = OLD.status THEN RETURN NEW; END IF;

  IF NEW.status = 'accepted' THEN
    IF NOT (NEW.payment_method = 'cash' OR NEW.payment_status = 'verified') THEN
      RAISE EXCEPTION 'PAGO_PENDIENTE: el pedido no se puede aceptar hasta verificar el pago';
    END IF;
    IF NEW.prescription_required AND NEW.prescription_status <> 'approved' THEN
      RAISE EXCEPTION 'RECETA_PENDIENTE: el pedido no se puede aceptar sin receta aprobada';
    END IF;
  END IF;

  IF NEW.status = 'picked_up' AND OLD.status = 'ready' AND NEW.pickup_pin_verified_at IS NULL THEN
    RAISE EXCEPTION 'PIN_RECOGIDA_REQUERIDO: el comercio debe validar el PIN de recogida del repartidor';
  END IF;

  IF NEW.status = 'on_the_way' AND NEW.pickup_pin_verified_at IS NULL THEN
    RAISE EXCEPTION 'PIN_RECOGIDA_REQUERIDO: valida el PIN de recogida antes de salir en camino';
  END IF;

  IF NEW.status = 'delivered' AND NEW.age_check_required AND NEW.age_verified_at IS NULL THEN
    RAISE EXCEPTION 'EDAD_NO_VERIFICADA: el repartidor debe verificar la cédula antes de entregar';
  END IF;

  IF NEW.status = 'delivered' AND NEW.delivery_pin_verified_at IS NULL THEN
    RAISE EXCEPTION 'PIN_ENTREGA_REQUERIDO: el repartidor debe validar el PIN de entrega del cliente';
  END IF;

  RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.guard_order_columns()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO 'public', 'pg_temp'
AS $$
BEGIN
  IF current_user IN ('authenticated', 'anon')
     AND public.get_my_role() IS DISTINCT FROM 'admin' THEN
    IF (NEW.customer_id, NEW.restaurant_id, NEW.business_type, NEW.subtotal, NEW.delivery_fee,
        NEW.discount, NEW.total, NEW.payment_method, NEW.payment_status, NEW.cash_tendered,
        NEW.change_due, NEW.transfer_deadline, NEW.age_check_required, NEW.age_verified_at,
        NEW.age_verified_by, NEW.prescription_required, NEW.prescription_status,
        NEW.prescription_path, NEW.prescription_reviewed_by, NEW.prescription_reviewed_at,
        NEW.prescription_note, NEW.business_amount, NEW.driver_amount, NEW.platform_amount,
        NEW.cancel_reason, NEW.refund_required,
        NEW.pickup_pin_verified_at, NEW.delivery_pin_verified_at,
        NEW.pickup_pin_locked, NEW.delivery_pin_locked)
       IS DISTINCT FROM
       (OLD.customer_id, OLD.restaurant_id, OLD.business_type, OLD.subtotal, OLD.delivery_fee,
        OLD.discount, OLD.total, OLD.payment_method, OLD.payment_status, OLD.cash_tendered,
        OLD.change_due, OLD.transfer_deadline, OLD.age_check_required, OLD.age_verified_at,
        OLD.age_verified_by, OLD.prescription_required, OLD.prescription_status,
        OLD.prescription_path, OLD.prescription_reviewed_by, OLD.prescription_reviewed_at,
        OLD.prescription_note, OLD.business_amount, OLD.driver_amount, OLD.platform_amount,
        OLD.cancel_reason, OLD.refund_required,
        OLD.pickup_pin_verified_at, OLD.delivery_pin_verified_at,
        OLD.pickup_pin_locked, OLD.delivery_pin_locked) THEN
      RAISE EXCEPTION 'COLUMNA_PROTEGIDA: ese dato solo se cambia desde las funciones del sistema';
    END IF;
  END IF;
  RETURN NEW;
END;
$$;

-- 7. accept_order mantiene status = 'ready' hasta que el comercio valide el pickup_pin (conserva soporte multi-tienda transfer_group_id)
CREATE OR REPLACE FUNCTION public.accept_order(p_order_id uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public', 'pg_temp'
AS $function$
DECLARE
  v_role     text;
  v_verif    text;
  v_group_id uuid;
  v_rows     int;
BEGIN
  SELECT role, estado_verificacion INTO v_role, v_verif
    FROM public.profiles
   WHERE id = auth.uid() AND COALESCE(is_active, true);

  IF v_role IS NULL THEN
    RAISE EXCEPTION 'Usuario no autenticado, sin perfil o cuenta desactivada';
  END IF;
  IF v_role <> 'repartidor' THEN
    RAISE EXCEPTION 'Solo los repartidores pueden aceptar pedidos (rol actual: %)', v_role;
  END IF;
  IF v_verif <> 'activo' THEN
    RAISE EXCEPTION 'REPARTIDOR_NO_ACTIVO';
  END IF;

  SELECT transfer_group_id INTO v_group_id
    FROM public.orders
   WHERE id = p_order_id;

  UPDATE public.orders
     SET courier_id = auth.uid()
   WHERE id         = p_order_id
     AND status     = 'ready'
     AND courier_id IS NULL;

  GET DIAGNOSTICS v_rows = ROW_COUNT;
  IF v_rows = 0 THEN
    RAISE EXCEPTION 'El pedido ya fue tomado por otro repartidor o no está disponible';
  END IF;

  -- Asignar al mismo motorizado las demás paradas de la misma compra multi-tienda (conservando status hasta validar PIN)
  IF v_group_id IS NOT NULL THEN
    UPDATE public.orders
       SET courier_id = auth.uid()
     WHERE transfer_group_id = v_group_id
       AND id <> p_order_id
       AND courier_id IS NULL
       AND status IN ('accepted', 'preparing', 'ready');
  END IF;

  INSERT INTO public.audit_log (user_id, action, table_name, record_id, new_data)
  VALUES (auth.uid(), 'accept_order', 'orders', p_order_id::text,
          jsonb_build_object('courier_id', auth.uid(), 'status', 'ready', 'transfer_group_id', v_group_id));
END;
$function$;

-- 8. Lectura aislada de PIN por rol (nunca visible para quien no corresponde)
CREATE OR REPLACE FUNCTION public.get_driver_pickup_pin(p_order_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
  v_uid   uuid := auth.uid();
  v_role  text := public.get_my_role();
  v_order public.orders%ROWTYPE;
  v_pins  public.order_pins%ROWTYPE;
BEGIN
  IF v_uid IS NULL THEN RAISE EXCEPTION 'SIN_PERMISO'; END IF;

  SELECT * INTO v_order FROM public.orders WHERE id = p_order_id;
  IF NOT FOUND THEN RAISE EXCEPTION 'PEDIDO_NO_ENCONTRADO'; END IF;

  IF NOT (v_role = 'admin' OR (v_role = 'repartidor' AND v_order.courier_id = v_uid)) THEN
    RAISE EXCEPTION 'SIN_PERMISO';
  END IF;

  SELECT * INTO v_pins FROM public.order_pins WHERE order_id = p_order_id;
  IF NOT FOUND THEN
    RETURN jsonb_build_object('pickup_pin', NULL, 'locked', false, 'verified', false);
  END IF;

  RETURN jsonb_build_object(
    'pickup_pin', CASE WHEN v_pins.pickup_verified_at IS NULL THEN v_pins.pickup_pin ELSE NULL END,
    'locked',     v_pins.pickup_locked,
    'verified',   v_pins.pickup_verified_at IS NOT NULL,
    'attempts',   v_pins.pickup_attempts
  );
END;
$$;

CREATE OR REPLACE FUNCTION public.get_customer_delivery_pin(p_order_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
  v_uid   uuid := auth.uid();
  v_role  text := public.get_my_role();
  v_order public.orders%ROWTYPE;
  v_pins  public.order_pins%ROWTYPE;
BEGIN
  IF v_uid IS NULL THEN RAISE EXCEPTION 'SIN_PERMISO'; END IF;

  SELECT * INTO v_order FROM public.orders WHERE id = p_order_id;
  IF NOT FOUND THEN RAISE EXCEPTION 'PEDIDO_NO_ENCONTRADO'; END IF;

  IF NOT (v_role = 'admin' OR v_order.customer_id = v_uid) THEN
    RAISE EXCEPTION 'SIN_PERMISO';
  END IF;

  SELECT * INTO v_pins FROM public.order_pins WHERE order_id = p_order_id;
  IF NOT FOUND THEN
    RETURN jsonb_build_object('delivery_pin', NULL, 'locked', false, 'verified', false);
  END IF;

  RETURN jsonb_build_object(
    'delivery_pin', CASE WHEN v_pins.delivery_verified_at IS NULL THEN v_pins.delivery_pin ELSE NULL END,
    'locked',       v_pins.delivery_locked,
    'verified',     v_pins.delivery_verified_at IS NOT NULL,
    'attempts',     v_pins.delivery_attempts
  );
END;
$$;

-- 9. Validación de PIN de RECOGIDA en servidor (Comercio -> pasa a picked_up)
CREATE OR REPLACE FUNCTION public.verify_order_pickup_pin(p_order_id uuid, p_pin text)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
  v_uid      uuid := auth.uid();
  v_role     text := public.get_my_role();
  v_order    public.orders%ROWTYPE;
  v_pins     public.order_pins%ROWTYPE;
  v_clean    text := regexp_replace(coalesce(p_pin, ''), '[^0-9]', '', 'g');
  v_attempt  integer;
BEGIN
  IF v_uid IS NULL THEN RAISE EXCEPTION 'SIN_PERMISO'; END IF;

  SELECT * INTO v_order FROM public.orders WHERE id = p_order_id FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'PEDIDO_NO_ENCONTRADO'; END IF;

  IF NOT (
    v_role = 'admin'
    OR EXISTS (
      SELECT 1 FROM public.restaurants r
       WHERE r.id = v_order.restaurant_id AND r.owner_id = v_uid
    )
  ) THEN
    RAISE EXCEPTION 'SIN_PERMISO';
  END IF;

  IF v_order.courier_id IS NULL THEN
    RETURN jsonb_build_object(
      'ok', false,
      'locked', false,
      'attempts_left', 3,
      'error', 'Espera a que un repartidor acepte el pedido antes de validar el PIN.'
    );
  END IF;

  IF v_order.status NOT IN ('ready', 'picked_up') THEN
    RETURN jsonb_build_object(
      'ok', false,
      'locked', false,
      'attempts_left', 0,
      'error', 'El pedido no está en estado Listo para recoger.'
    );
  END IF;

  SELECT * INTO v_pins FROM public.order_pins WHERE order_id = p_order_id FOR UPDATE;
  IF NOT FOUND THEN
    RETURN jsonb_build_object('ok', false, 'locked', false, 'attempts_left', 3, 'error', 'PIN no inicializado.');
  END IF;

  IF v_pins.pickup_verified_at IS NOT NULL THEN
    RETURN jsonb_build_object('ok', true, 'status', v_order.status, 'already_verified', true);
  END IF;

  IF v_pins.pickup_locked THEN
    INSERT INTO public.order_pin_audit (order_id, stage, actor_id, actor_role, attempt_number, result, note)
    VALUES (p_order_id, 'pickup', v_uid, v_role, v_pins.pickup_attempts, 'blocked', 'Intento con etapa pickup bloqueada');

    RETURN jsonb_build_object(
      'ok', false,
      'locked', true,
      'attempts_left', 0,
      'error', 'PIN bloqueado por exceso de intentos fallidos. Se notificó al administrador.'
    );
  END IF;

  IF length(v_clean) <> 4 THEN
    RETURN jsonb_build_object(
      'ok', false,
      'locked', false,
      'attempts_left', GREATEST(3 - v_pins.pickup_attempts, 0),
      'error', 'Ingresa los 4 dígitos del PIN del repartidor.'
    );
  END IF;

  IF v_clean = v_pins.pickup_pin THEN
    v_attempt := v_pins.pickup_attempts + 1;
    UPDATE public.order_pins
       SET pickup_verified_at = now(),
           pickup_verified_by = v_uid,
           updated_at         = now()
     WHERE order_id = p_order_id;

    UPDATE public.orders
       SET status                 = 'picked_up',
           pickup_pin_verified_at = now(),
           updated_at             = now()
     WHERE id = p_order_id;

    INSERT INTO public.order_pin_audit (order_id, stage, actor_id, actor_role, attempt_number, result, note)
    VALUES (p_order_id, 'pickup', v_uid, v_role, v_attempt, 'success', 'PIN de recogida validado');

    INSERT INTO public.audit_log (user_id, action, table_name, record_id, new_data)
    VALUES (v_uid, 'pin_verification', 'orders', p_order_id::text,
            jsonb_build_object('stage', 'pickup', 'result', 'success', 'attempt', v_attempt));

    RETURN jsonb_build_object('ok', true, 'status', 'picked_up');
  ELSE
    v_attempt := v_pins.pickup_attempts + 1;
    IF v_attempt >= 3 THEN
      UPDATE public.order_pins
         SET pickup_attempts = v_attempt,
             pickup_locked   = true,
             updated_at      = now()
       WHERE order_id = p_order_id;

      UPDATE public.orders
         SET pickup_pin_locked = true,
             updated_at        = now()
       WHERE id = p_order_id;

      INSERT INTO public.order_pin_audit (order_id, stage, actor_id, actor_role, attempt_number, result, note)
      VALUES (p_order_id, 'pickup', v_uid, v_role, v_attempt, 'locked', 'Bloqueado tras 3 intentos fallidos');

      INSERT INTO public.audit_log (user_id, action, table_name, record_id, new_data)
      VALUES (v_uid, 'pin_locked', 'orders', p_order_id::text,
              jsonb_build_object('stage', 'pickup', 'attempts', v_attempt));

      INSERT INTO public.admin_notifications (type, order_id, title, message)
      VALUES (
        'pin_locked_pickup',
        p_order_id,
        'PIN de recogida bloqueado',
        format('Pedido #%s (%s) bloqueado tras 3 intentos fallidos al validar PIN de recogida.', upper(left(p_order_id::text, 8)), v_order.restaurant_name)
      );

      RETURN jsonb_build_object(
        'ok', false,
        'locked', true,
        'attempts_left', 0,
        'error', 'Máximo de 3 intentos alcanzado. Entrega bloqueada y administrador notificado.'
      );
    ELSE
      UPDATE public.order_pins
         SET pickup_attempts = v_attempt,
             updated_at      = now()
       WHERE order_id = p_order_id;

      INSERT INTO public.order_pin_audit (order_id, stage, actor_id, actor_role, attempt_number, result, note)
      VALUES (p_order_id, 'pickup', v_uid, v_role, v_attempt, 'invalid', 'PIN de recogida incorrecto');

      INSERT INTO public.audit_log (user_id, action, table_name, record_id, new_data)
      VALUES (v_uid, 'pin_verification', 'orders', p_order_id::text,
              jsonb_build_object('stage', 'pickup', 'result', 'invalid', 'attempt', v_attempt));

      RETURN jsonb_build_object(
        'ok', false,
        'locked', false,
        'attempts_left', 3 - v_attempt,
        'error', format('PIN incorrecto. Te %s %s %s.',
          CASE WHEN 3 - v_attempt = 1 THEN 'queda' ELSE 'quedan' END,
          3 - v_attempt,
          CASE WHEN 3 - v_attempt = 1 THEN 'intento' ELSE 'intentos' END)
      );
    END IF;
  END IF;
END;
$$;

-- 10. Validación de PIN de ENTREGA en servidor (Repartidor -> pasa a delivered; en efectivo primero valida PIN y luego confirma cobro)
CREATE OR REPLACE FUNCTION public.verify_order_delivery_pin(
  p_order_id       uuid,
  p_pin            text DEFAULT NULL,
  p_confirm_cash   boolean DEFAULT false
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
  v_uid      uuid := auth.uid();
  v_role     text := public.get_my_role();
  v_order    public.orders%ROWTYPE;
  v_pins     public.order_pins%ROWTYPE;
  v_clean    text := regexp_replace(coalesce(p_pin, ''), '[^0-9]', '', 'g');
  v_attempt  integer;
BEGIN
  IF v_uid IS NULL THEN RAISE EXCEPTION 'SIN_PERMISO'; END IF;

  SELECT * INTO v_order FROM public.orders WHERE id = p_order_id FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'PEDIDO_NO_ENCONTRADO'; END IF;

  IF NOT (v_role = 'admin' OR (v_role = 'repartidor' AND v_order.courier_id = v_uid)) THEN
    RAISE EXCEPTION 'SIN_PERMISO';
  END IF;

  IF v_order.status <> 'on_the_way' THEN
    IF v_order.status = 'delivered' THEN
      RETURN jsonb_build_object('ok', true, 'pin_verified', true, 'status', 'delivered', 'requires_cash_confirmation', false);
    END IF;
    RETURN jsonb_build_object('ok', false, 'locked', false, 'attempts_left', 0, 'error', 'El pedido debe estar en camino para validar la entrega.');
  END IF;

  IF v_order.age_check_required AND v_order.age_verified_at IS NULL THEN
    RETURN jsonb_build_object('ok', false, 'locked', false, 'attempts_left', 3, 'error', 'Verifica primero la mayoría de edad (+18) del cliente.');
  END IF;

  SELECT * INTO v_pins FROM public.order_pins WHERE order_id = p_order_id FOR UPDATE;
  IF NOT FOUND THEN
    RETURN jsonb_build_object('ok', false, 'locked', false, 'attempts_left', 3, 'error', 'PIN de entrega no encontrado.');
  END IF;

  -- Paso 2 en efectivo: si el PIN ya fue verificado y ahora confirma cobro
  IF v_pins.delivery_verified_at IS NOT NULL THEN
    IF v_order.payment_method = 'cash' AND NOT COALESCE(p_confirm_cash, false) THEN
      RETURN jsonb_build_object('ok', true, 'pin_verified', true, 'requires_cash_confirmation', true, 'status', 'on_the_way');
    END IF;

    UPDATE public.orders
       SET status     = 'delivered',
           updated_at = now()
     WHERE id = p_order_id;

    INSERT INTO public.order_pin_audit (order_id, stage, actor_id, actor_role, attempt_number, result, note)
    VALUES (p_order_id, 'delivery', v_uid, v_role, GREATEST(v_pins.delivery_attempts, 1), 'success', 'Cobro en efectivo confirmado y pedido entregado');

    RETURN jsonb_build_object('ok', true, 'pin_verified', true, 'requires_cash_confirmation', false, 'status', 'delivered');
  END IF;

  IF v_pins.delivery_locked THEN
    INSERT INTO public.order_pin_audit (order_id, stage, actor_id, actor_role, attempt_number, result, note)
    VALUES (p_order_id, 'delivery', v_uid, v_role, v_pins.delivery_attempts, 'blocked', 'Intento con etapa delivery bloqueada');

    RETURN jsonb_build_object(
      'ok', false,
      'locked', true,
      'attempts_left', 0,
      'error', 'Entrega bloqueada tras 3 intentos fallidos. Contacta al administrador.'
    );
  END IF;

  IF length(v_clean) <> 4 THEN
    RETURN jsonb_build_object(
      'ok', false,
      'locked', false,
      'attempts_left', GREATEST(3 - v_pins.delivery_attempts, 0),
      'error', 'Ingresa los 4 dígitos del PIN de entrega.'
    );
  END IF;

  IF v_clean = v_pins.delivery_pin THEN
    v_attempt := v_pins.delivery_attempts + 1;
    UPDATE public.order_pins
       SET delivery_verified_at = now(),
           delivery_verified_by = v_uid,
           updated_at           = now()
     WHERE order_id = p_order_id;

    UPDATE public.orders
       SET delivery_pin_verified_at = now(),
           updated_at               = now()
     WHERE id = p_order_id;

    INSERT INTO public.order_pin_audit (order_id, stage, actor_id, actor_role, attempt_number, result, note)
    VALUES (p_order_id, 'delivery', v_uid, v_role, v_attempt, 'success', 'PIN de entrega validado');

    INSERT INTO public.audit_log (user_id, action, table_name, record_id, new_data)
    VALUES (v_uid, 'pin_verification', 'orders', p_order_id::text,
            jsonb_build_object('stage', 'delivery', 'result', 'success', 'attempt', v_attempt));

    -- En pago en efectivo: el PIN se valida ANTES de confirmar el cobro
    IF v_order.payment_method = 'cash' AND NOT COALESCE(p_confirm_cash, false) THEN
      RETURN jsonb_build_object(
        'ok', true,
        'pin_verified', true,
        'requires_cash_confirmation', true,
        'status', 'on_the_way'
      );
    END IF;

    UPDATE public.orders
       SET status     = 'delivered',
           updated_at = now()
     WHERE id = p_order_id;

    RETURN jsonb_build_object(
      'ok', true,
      'pin_verified', true,
      'requires_cash_confirmation', false,
      'status', 'delivered'
    );
  ELSE
    v_attempt := v_pins.delivery_attempts + 1;
    IF v_attempt >= 3 THEN
      UPDATE public.order_pins
         SET delivery_attempts = v_attempt,
             delivery_locked   = true,
             updated_at        = now()
       WHERE order_id = p_order_id;

      UPDATE public.orders
         SET delivery_pin_locked = true,
             updated_at          = now()
       WHERE id = p_order_id;

      INSERT INTO public.order_pin_audit (order_id, stage, actor_id, actor_role, attempt_number, result, note)
      VALUES (p_order_id, 'delivery', v_uid, v_role, v_attempt, 'locked', 'Entrega bloqueada tras 3 intentos fallidos');

      INSERT INTO public.audit_log (user_id, action, table_name, record_id, new_data)
      VALUES (v_uid, 'pin_locked', 'orders', p_order_id::text,
              jsonb_build_object('stage', 'delivery', 'attempts', v_attempt));

      INSERT INTO public.admin_notifications (type, order_id, title, message)
      VALUES (
        'pin_locked_delivery',
        p_order_id,
        'PIN de entrega bloqueado',
        format('Pedido #%s bloqueado tras 3 intentos fallidos del repartidor al validar PIN de entrega.', upper(left(p_order_id::text, 8)))
      );

      RETURN jsonb_build_object(
        'ok', false,
        'locked', true,
        'attempts_left', 0,
        'error', 'Máximo de 3 intentos alcanzado. Entrega bloqueada y administrador notificado.'
      );
    ELSE
      UPDATE public.order_pins
         SET delivery_attempts = v_attempt,
             updated_at        = now()
       WHERE order_id = p_order_id;

      INSERT INTO public.order_pin_audit (order_id, stage, actor_id, actor_role, attempt_number, result, note)
      VALUES (p_order_id, 'delivery', v_uid, v_role, v_attempt, 'invalid', 'PIN de entrega incorrecto');

      INSERT INTO public.audit_log (user_id, action, table_name, record_id, new_data)
      VALUES (v_uid, 'pin_verification', 'orders', p_order_id::text,
              jsonb_build_object('stage', 'delivery', 'result', 'invalid', 'attempt', v_attempt));

      RETURN jsonb_build_object(
        'ok', false,
        'locked', false,
        'attempts_left', 3 - v_attempt,
        'error', format('PIN incorrecto. Te %s %s %s.',
          CASE WHEN 3 - v_attempt = 1 THEN 'queda' ELSE 'quedan' END,
          3 - v_attempt,
          CASE WHEN 3 - v_attempt = 1 THEN 'intento' ELSE 'intentos' END)
      );
    END IF;
  END IF;
END;
$$;

-- 11. Función admin para desbloquear un PIN si fue bloqueado por 3 intentos fallidos
CREATE OR REPLACE FUNCTION public.admin_unlock_order_pin(p_order_id uuid, p_stage text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
  IF public.get_my_role() IS DISTINCT FROM 'admin' THEN
    RAISE EXCEPTION 'SOLO_ADMIN';
  END IF;

  IF p_stage = 'pickup' THEN
    UPDATE public.order_pins
       SET pickup_attempts = 0, pickup_locked = false, updated_at = now()
     WHERE order_id = p_order_id;
    UPDATE public.orders
       SET pickup_pin_locked = false, updated_at = now()
     WHERE id = p_order_id;
  ELSIF p_stage = 'delivery' THEN
    UPDATE public.order_pins
       SET delivery_attempts = 0, delivery_locked = false, updated_at = now()
     WHERE order_id = p_order_id;
    UPDATE public.orders
       SET delivery_pin_locked = false, updated_at = now()
     WHERE id = p_order_id;
  ELSE
    RAISE EXCEPTION 'ETAPA_INVALIDA';
  END IF;

  INSERT INTO public.audit_log (user_id, action, table_name, record_id, new_data)
  VALUES (auth.uid(), 'pin_unlocked', 'orders', p_order_id::text, jsonb_build_object('stage', p_stage));
END;
$$;

-- Permisos estrictos de ejecución
REVOKE ALL ON FUNCTION public.generate_order_pins_on_insert() FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.get_driver_pickup_pin(uuid) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.get_customer_delivery_pin(uuid) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.verify_order_pickup_pin(uuid, text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.verify_order_delivery_pin(uuid, text, boolean) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.admin_unlock_order_pin(uuid, text) FROM PUBLIC, anon;

GRANT EXECUTE ON FUNCTION public.get_driver_pickup_pin(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_customer_delivery_pin(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.verify_order_pickup_pin(uuid, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.verify_order_delivery_pin(uuid, text, boolean) TO authenticated;
GRANT EXECUTE ON FUNCTION public.admin_unlock_order_pin(uuid, text) TO authenticated;
