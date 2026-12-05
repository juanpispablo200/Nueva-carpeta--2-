-- ============================================================================
-- 08_chat_farmacia.sql
-- Chat cliente-farmacia con acuerdo mutuo (Jagoo):
--   - Tablas: conversaciones, mensajes, propuestas
--   - RPCs: iniciar_chat_farmacia, enviar_propuesta_farmacia, aceptar_propuesta,
--           expirar_propuestas_vencidas
--   - RLS estricto (solo cliente, dueño de la farmacia o admin; propuestas
--     aceptadas son inmutables)
--   - Realtime activado para conversaciones, mensajes y propuestas
-- ============================================================================

-- Configuración de tiempo de expiración de propuesta (10 min por defecto)
INSERT INTO public.settings (key, value)
VALUES ('pharmacy_proposal_timeout_minutes', '10')
ON CONFLICT (key) DO NOTHING;

-- 1. Tabla public.conversaciones
CREATE TABLE IF NOT EXISTS public.conversaciones (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  pedido_id   uuid REFERENCES public.orders(id) ON DELETE SET NULL,
  cliente_id  uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  negocio_id  text NOT NULL REFERENCES public.restaurants(id) ON DELETE CASCADE,
  estado      text NOT NULL DEFAULT 'en_conversacion'
              CHECK (estado IN ('en_conversacion', 'confirmado', 'expirado', 'cancelado')),
  creado_en   timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.conversaciones ENABLE ROW LEVEL SECURITY;

CREATE INDEX IF NOT EXISTS idx_conversaciones_cliente
  ON public.conversaciones (cliente_id, creado_en DESC);

CREATE INDEX IF NOT EXISTS idx_conversaciones_negocio
  ON public.conversaciones (negocio_id, estado, creado_en DESC);

-- 2. Tabla public.mensajes
CREATE TABLE IF NOT EXISTS public.mensajes (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  conversacion_id uuid NOT NULL REFERENCES public.conversaciones(id) ON DELETE CASCADE,
  autor_id        uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  tipo            text NOT NULL CHECK (tipo IN ('texto', 'lista_cliente', 'propuesta', 'sistema')),
  contenido       jsonb NOT NULL DEFAULT '{}'::jsonb,
  creado_en       timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.mensajes ENABLE ROW LEVEL SECURITY;

CREATE INDEX IF NOT EXISTS idx_mensajes_conv_fecha
  ON public.mensajes (conversacion_id, creado_en ASC);

-- 3. Tabla public.propuestas
CREATE TABLE IF NOT EXISTS public.propuestas (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  conversacion_id uuid NOT NULL REFERENCES public.conversaciones(id) ON DELETE CASCADE,
  version         integer NOT NULL DEFAULT 1,
  items           jsonb NOT NULL DEFAULT '[]'::jsonb,
  subtotal        numeric(10,2) NOT NULL DEFAULT 0,
  envio           numeric(10,2) NOT NULL DEFAULT 0,
  total           numeric(10,2) NOT NULL DEFAULT 0,
  acepta_cliente  boolean NOT NULL DEFAULT false,
  acepta_negocio  boolean NOT NULL DEFAULT false,
  estado          text NOT NULL DEFAULT 'activa'
                  CHECK (estado IN ('activa', 'reemplazada', 'aceptada', 'expirada')),
  expira_en       timestamptz NOT NULL DEFAULT (now() + interval '10 minutes'),
  creado_en       timestamptz NOT NULL DEFAULT now(),
  UNIQUE (conversacion_id, version)
);

ALTER TABLE public.propuestas ENABLE ROW LEVEL SECURITY;

CREATE INDEX IF NOT EXISTS idx_propuestas_conv_version
  ON public.propuestas (conversacion_id, version DESC);

-- Helper: verificar si auth.uid() es participante de una conversación
CREATE OR REPLACE FUNCTION public.es_participante_conversacion(p_conv_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM public.conversaciones c
    LEFT JOIN public.restaurants r ON r.id = c.negocio_id
    WHERE c.id = p_conv_id
      AND (
        c.cliente_id = auth.uid()
        OR r.owner_id = auth.uid()
        OR public.get_my_role() = 'admin'
      )
  );
$$;

-- 4. Políticas RLS en conversaciones, mensajes y propuestas
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='conversaciones' AND policyname='conv_select_participant'
  ) THEN
    CREATE POLICY conv_select_participant ON public.conversaciones
      FOR SELECT USING (public.es_participante_conversacion(id));
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='conversaciones' AND policyname='conv_insert_customer'
  ) THEN
    CREATE POLICY conv_insert_customer ON public.conversaciones
      FOR INSERT WITH CHECK (cliente_id = auth.uid());
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='conversaciones' AND policyname='conv_update_participant'
  ) THEN
    CREATE POLICY conv_update_participant ON public.conversaciones
      FOR UPDATE USING (public.es_participante_conversacion(id));
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='mensajes' AND policyname='msg_select_participant'
  ) THEN
    CREATE POLICY msg_select_participant ON public.mensajes
      FOR SELECT USING (public.es_participante_conversacion(conversacion_id));
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='mensajes' AND policyname='msg_insert_participant'
  ) THEN
    CREATE POLICY msg_insert_participant ON public.mensajes
      FOR INSERT WITH CHECK (
        autor_id = auth.uid()
        AND public.es_participante_conversacion(conversacion_id)
      );
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='propuestas' AND policyname='prop_select_participant'
  ) THEN
    CREATE POLICY prop_select_participant ON public.propuestas
      FOR SELECT USING (public.es_participante_conversacion(conversacion_id));
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='propuestas' AND policyname='prop_insert_pharmacy'
  ) THEN
    CREATE POLICY prop_insert_pharmacy ON public.propuestas
      FOR INSERT WITH CHECK (
        EXISTS (
          SELECT 1
          FROM public.conversaciones c
          JOIN public.restaurants r ON r.id = c.negocio_id
          WHERE c.id = propuestas.conversacion_id
            AND (r.owner_id = auth.uid() OR public.get_my_role() = 'admin')
        )
      );
  END IF;

  -- Nadie puede modificar una propuesta ya aceptada
  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename='propuestas' AND policyname='prop_update_not_accepted'
  ) THEN
    CREATE POLICY prop_update_not_accepted ON public.propuestas
      FOR UPDATE USING (
        estado <> 'aceptada'
        AND public.es_participante_conversacion(conversacion_id)
      );
  END IF;
END $$;

-- Trigger extra de inmutabilidad en propuestas ya aceptadas (protege incluso llamadas directas)
CREATE OR REPLACE FUNCTION public.trg_lock_accepted_propuesta()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
  IF OLD.estado = 'aceptada' THEN
    RAISE EXCEPTION 'PROPUESTA_BLOQUEADA_YA_ACEPTADA';
  END IF;
  RETURN NEW;
END;
$$;

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_trigger WHERE tgname = 'trg_propuestas_lock_accepted') THEN
    CREATE TRIGGER trg_propuestas_lock_accepted
      BEFORE UPDATE ON public.propuestas
      FOR EACH ROW
      EXECUTE FUNCTION public.trg_lock_accepted_propuesta();
  END IF;
END $$;

-- 5. Habilitar Realtime en conversaciones, mensajes y propuestas
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname='supabase_realtime' AND schemaname='public' AND tablename='conversaciones'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.conversaciones;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname='supabase_realtime' AND schemaname='public' AND tablename='mensajes'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.mensajes;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname='supabase_realtime' AND schemaname='public' AND tablename='propuestas'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.propuestas;
  END IF;
END $$;

-- 6. RPC: iniciar o retomar conversación abierta con una farmacia
CREATE OR REPLACE FUNCTION public.iniciar_chat_farmacia(
  p_negocio_id text
) RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid uuid := auth.uid();
  v_rest public.restaurants%ROWTYPE;
  v_conv_id uuid;
BEGIN
  IF v_uid IS NULL THEN RAISE EXCEPTION 'NO_AUTENTICADO'; END IF;

  SELECT * INTO v_rest FROM public.restaurants WHERE id = p_negocio_id AND is_active;
  IF NOT FOUND THEN RAISE EXCEPTION 'FARMACIA_NO_DISPONIBLE'; END IF;
  IF v_rest.business_type::text <> 'farmacia' THEN
    RAISE EXCEPTION 'SOLO_FARMACIAS';
  END IF;

  -- Si ya existe una conversación activa con esta farmacia, retomarla
  SELECT id INTO v_conv_id
  FROM public.conversaciones
  WHERE cliente_id = v_uid
    AND negocio_id = p_negocio_id
    AND estado = 'en_conversacion'
  ORDER BY creado_en DESC
  LIMIT 1;

  IF v_conv_id IS NOT NULL THEN
    RETURN v_conv_id;
  END IF;

  INSERT INTO public.conversaciones (cliente_id, negocio_id, estado)
  VALUES (v_uid, p_negocio_id, 'en_conversacion')
  RETURNING id INTO v_conv_id;

  -- Aviso obligatorio de receta médica en el chat
  INSERT INTO public.mensajes (conversacion_id, autor_id, tipo, contenido)
  VALUES (
    v_conv_id,
    v_uid,
    'sistema',
    jsonb_build_object(
      'texto',
      'Chat iniciado con ' || v_rest.name || '. Aviso importante: para medicamentos que requieran receta médica, la farmacia deberá validarla directamente antes de confirmar el pedido.'
    )
  );

  RETURN v_conv_id;
END;
$$;

-- 7. RPC: farmacia envía nueva versión de propuesta (reemplaza cualquier activa previa)
CREATE OR REPLACE FUNCTION public.enviar_propuesta_farmacia(
  p_conversacion_id uuid,
  p_items jsonb,
  p_envio numeric DEFAULT 1.50
) RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid uuid := auth.uid();
  v_conv public.conversaciones%ROWTYPE;
  v_rest public.restaurants%ROWTYPE;
  v_next_version integer;
  v_subtotal numeric(10,2) := 0;
  v_envio numeric(10,2) := GREATEST(COALESCE(p_envio, 0), 0);
  v_total numeric(10,2);
  v_timeout_min integer := 10;
  v_expira timestamptz;
  v_prop_id uuid;
  v_item record;
BEGIN
  IF v_uid IS NULL THEN RAISE EXCEPTION 'NO_AUTENTICADO'; END IF;

  SELECT * INTO v_conv FROM public.conversaciones WHERE id = p_conversacion_id;
  IF NOT FOUND THEN RAISE EXCEPTION 'CONVERSACION_NO_ENCONTRADA'; END IF;
  IF v_conv.estado <> 'en_conversacion' THEN RAISE EXCEPTION 'CONVERSACION_CERRADA'; END IF;

  SELECT * INTO v_rest FROM public.restaurants WHERE id = v_conv.negocio_id;
  IF v_rest.owner_id <> v_uid AND public.get_my_role() <> 'admin' THEN
    RAISE EXCEPTION 'SOLO_FARMACIA_DUENA';
  END IF;

  IF p_items IS NULL OR jsonb_typeof(p_items) <> 'array' OR jsonb_array_length(p_items) = 0 THEN
    RAISE EXCEPTION 'PROPUESTA_SIN_ITEMS';
  END IF;

  FOR v_item IN
    SELECT * FROM jsonb_to_recordset(p_items)
      AS x(nombre text, cantidad integer, precio_unitario numeric, disponible boolean)
  LOOP
    IF COALESCE(v_item.disponible, true) THEN
      v_subtotal := v_subtotal + round(COALESCE(v_item.precio_unitario, 0) * GREATEST(COALESCE(v_item.cantidad, 1), 1), 2);
    END IF;
  END LOOP;

  v_total := round(v_subtotal + v_envio, 2);

  SELECT COALESCE((SELECT value::integer FROM public.settings WHERE key = 'pharmacy_proposal_timeout_minutes'), 10)
    INTO v_timeout_min;
  v_expira := now() + make_interval(mins => v_timeout_min);

  -- Marcar propuestas activas anteriores como reemplazadas
  UPDATE public.propuestas
  SET estado = 'reemplazada'
  WHERE conversacion_id = p_conversacion_id
    AND estado = 'activa';

  SELECT COALESCE(max(version), 0) + 1 INTO v_next_version
  FROM public.propuestas
  WHERE conversacion_id = p_conversacion_id;

  INSERT INTO public.propuestas (
    conversacion_id, version, items, subtotal, envio, total,
    acepta_cliente, acepta_negocio, estado, expira_en
  ) VALUES (
    p_conversacion_id, v_next_version, p_items, v_subtotal, v_envio, v_total,
    false, true, 'activa', v_expira
  ) RETURNING id INTO v_prop_id;

  INSERT INTO public.mensajes (conversacion_id, autor_id, tipo, contenido)
  VALUES (
    p_conversacion_id,
    v_uid,
    'propuesta',
    jsonb_build_object(
      'propuesta_id', v_prop_id,
      'version', v_next_version,
      'subtotal', v_subtotal,
      'envio', v_envio,
      'total', v_total,
      'expira_en', v_expira
    )
  );

  RETURN jsonb_build_object(
    'propuesta_id', v_prop_id,
    'version', v_next_version,
    'subtotal', v_subtotal,
    'envio', v_envio,
    'total', v_total,
    'expira_en', v_expira
  );
END;
$$;

-- 8. RPC: aceptar_propuesta(propuesta_id) — doble aceptación atómica + despacho a repartidores
CREATE OR REPLACE FUNCTION public.aceptar_propuesta(
  p_propuesta_id uuid,
  p_payment_method text DEFAULT 'cash',
  p_delivery_address text DEFAULT NULL,
  p_delivery_lat double precision DEFAULT NULL,
  p_delivery_lng double precision DEFAULT NULL,
  p_delivery_reference text DEFAULT NULL
) RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid uuid := auth.uid();
  v_prop public.propuestas%ROWTYPE;
  v_conv public.conversaciones%ROWTYPE;
  v_rest public.restaurants%ROWTYPE;
  v_is_customer boolean;
  v_is_pharmacy boolean;
  v_new_cli boolean;
  v_new_neg boolean;
  v_order_id uuid;
  v_pct record;
  v_biz_amt numeric(10,2);
  v_drv_amt numeric(10,2);
  v_plat_amt numeric(10,2);
  v_pay text := CASE WHEN p_payment_method IN ('cash', 'transfer') THEN p_payment_method ELSE 'cash' END;
  v_addr text;
  v_order_status text;
  v_item record;
BEGIN
  IF v_uid IS NULL THEN RAISE EXCEPTION 'NO_AUTENTICADO'; END IF;

  -- Bloquear la fila de propuesta para atomicidad
  SELECT * INTO v_prop FROM public.propuestas WHERE id = p_propuesta_id FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'PROPUESTA_NO_ENCONTRADA'; END IF;

  SELECT * INTO v_conv FROM public.conversaciones WHERE id = v_prop.conversacion_id FOR UPDATE;
  SELECT * INTO v_rest FROM public.restaurants WHERE id = v_conv.negocio_id;

  v_is_customer := (v_conv.cliente_id = v_uid);
  v_is_pharmacy := (v_rest.owner_id = v_uid OR public.get_my_role() = 'admin');

  IF NOT v_is_customer AND NOT v_is_pharmacy THEN
    RAISE EXCEPTION 'NO_PARTICIPANTE';
  END IF;

  IF v_prop.estado = 'aceptada' THEN
    RETURN jsonb_build_object(
      'estado', 'aceptada',
      'pedido_id', v_conv.pedido_id,
      'acepta_cliente', true,
      'acepta_negocio', true
    );
  END IF;

  IF v_prop.estado <> 'activa' THEN
    RAISE EXCEPTION 'PROPUESTA_NO_ACTIVA';
  END IF;

  IF v_prop.expira_en < now() THEN
    UPDATE public.propuestas SET estado = 'expirada' WHERE id = v_prop.id;
    UPDATE public.conversaciones SET estado = 'expirado' WHERE id = v_conv.id AND estado = 'en_conversacion';
    RAISE EXCEPTION 'PROPUESTA_EXPIRADA';
  END IF;

  v_new_cli := v_prop.acepta_cliente OR v_is_customer;
  v_new_neg := v_prop.acepta_negocio OR v_is_pharmacy;

  IF v_new_cli AND v_new_neg THEN
    -- Ambos aceptaron: confirmar pedido atómicamente y dejarlo listo para repartidores
    SELECT COALESCE(
      NULLIF(trim(COALESCE(p_delivery_address, '')), ''),
      (SELECT full_address FROM public.addresses WHERE user_id = v_conv.cliente_id ORDER BY is_primary DESC, created_at DESC LIMIT 1),
      'Dirección del cliente'
    ) INTO v_addr;

    SELECT * INTO v_pct FROM public.get_split_pcts(v_rest.business_type);
    v_biz_amt  := round(v_prop.subtotal * v_pct.pct_negocio / 100, 2);
    v_drv_amt  := round(v_prop.subtotal * v_pct.pct_driver  / 100, 2) + v_prop.envio;
    v_plat_amt := GREATEST(v_prop.total - v_biz_amt - v_drv_amt, 0);

    -- Efectivo sale listo ('ready') para Jagoo Rider; transferencia queda en 'pending' hasta verificar comprobante
    v_order_status := CASE WHEN v_pay = 'cash' THEN 'ready' ELSE 'pending' END;

    INSERT INTO public.orders (
      customer_id, restaurant_id, restaurant_name, restaurant_logo_url,
      subtotal, delivery_fee, discount, total, status,
      delivery_address, delivery_lat, delivery_lng, delivery_reference,
      business_type, payment_method, payment_status,
      cash_tendered, change_due,
      business_amount, driver_amount, platform_amount
    ) VALUES (
      v_conv.cliente_id, v_rest.id, v_rest.name, COALESCE(v_rest.logo_url, ''),
      v_prop.subtotal, v_prop.envio, 0, v_prop.total, v_order_status,
      v_addr, p_delivery_lat, p_delivery_lng, p_delivery_reference,
      v_rest.business_type, v_pay, 'pending',
      CASE WHEN v_pay = 'cash' THEN v_prop.total ELSE NULL END,
      CASE WHEN v_pay = 'cash' THEN 0 ELSE NULL END,
      v_biz_amt, v_drv_amt, v_plat_amt
    ) RETURNING id INTO v_order_id;

    -- Insertar ítems acordados en order_items
    FOR v_item IN
      SELECT * FROM jsonb_to_recordset(v_prop.items)
        AS x(nombre text, cantidad integer, precio_unitario numeric, disponible boolean)
    LOOP
      IF COALESCE(v_item.disponible, true) THEN
        INSERT INTO public.order_items (
          order_id, dish_id, dish_name, unit_price, quantity,
          selected_options_json, special_instructions
        ) VALUES (
          v_order_id,
          'chat_' || substr(md5(COALESCE(v_item.nombre, '')), 1, 8),
          COALESCE(v_item.nombre, 'Producto farmacia'),
          COALESCE(v_item.precio_unitario, 0),
          GREATEST(COALESCE(v_item.cantidad, 1), 1),
          '[]'::jsonb,
          'Pedido acordado por chat farmacia'
        );
      END IF;
    END LOOP;

    UPDATE public.propuestas
    SET acepta_cliente = true,
        acepta_negocio = true,
        estado = 'aceptada'
    WHERE id = v_prop.id;

    UPDATE public.conversaciones
    SET estado = 'confirmado',
        pedido_id = v_order_id
    WHERE id = v_conv.id;

    INSERT INTO public.mensajes (conversacion_id, autor_id, tipo, contenido)
    VALUES (
      v_conv.id,
      v_uid,
      'sistema',
      jsonb_build_object(
        'texto',
        '¡Acuerdo confirmado! Pedido #' || left(v_order_id::text, 8) || ' enviado a repartidores de Jagoo Rider (' ||
        CASE WHEN v_pay = 'cash' THEN 'Efectivo' ELSE 'Transferencia' END || ', total $' || to_char(v_prop.total, 'FM999990.00') || ').'
      )
    );

    RETURN jsonb_build_object(
      'estado', 'aceptada',
      'pedido_id', v_order_id,
      'total', v_prop.total,
      'acepta_cliente', true,
      'acepta_negocio', true
    );
  ELSE
    UPDATE public.propuestas
    SET acepta_cliente = v_new_cli,
        acepta_negocio = v_new_neg
    WHERE id = v_prop.id;

    RETURN jsonb_build_object(
      'estado', 'activa',
      'pedido_id', NULL,
      'acepta_cliente', v_new_cli,
      'acepta_negocio', v_new_neg
    );
  END IF;
END;
$$;

-- 9. RPC: expirar propuestas vencidas (puede llamarse desde cron o cliente)
CREATE OR REPLACE FUNCTION public.expirar_propuestas_vencidas()
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_count integer;
BEGIN
  WITH expired AS (
    UPDATE public.propuestas
    SET estado = 'expirada'
    WHERE estado = 'activa'
      AND expira_en < now()
    RETURNING conversacion_id
  )
  UPDATE public.conversaciones c
  SET estado = 'expirado'
  FROM expired e
  WHERE c.id = e.conversacion_id
    AND c.estado = 'en_conversacion';

  GET DIAGNOSTICS v_count = ROW_COUNT;
  RETURN v_count;
END;
$$;
